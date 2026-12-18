data "aws_availability_zones" "available" {
  state = "available"
}

data "aws_ecr_repository" "service" {
  for_each = toset(["employee-api", "sync-worker"])

  name = "${var.project}/${each.key}"
}

locals {
  name = "${var.project}-${var.environment}"
  azs  = slice(data.aws_availability_zones.available.names, 0, var.az_count)

  db_secret_arn = module.database.master_user_secret_arn
  db_environment = {
    DB_URL = "jdbc:postgresql://${module.database.address}:${module.database.port}/${module.database.database_name}?sslmode=require"
  }
  db_secrets = {
    DB_USERNAME = "${local.db_secret_arn}:username::"
    DB_PASSWORD = "${local.db_secret_arn}:password::"
  }
  common_environment = {
    AWS_REGION                        = var.region
    LOGGING_STRUCTURED_FORMAT_CONSOLE = "ecs"
  }
}

module "network" {
  source = "../../modules/network"

  name               = local.name
  cidr_block         = var.vpc_cidr
  availability_zones = local.azs
  enable_nat_gateway = var.enable_nat_gateway
}

module "file_ingest" {
  source = "../../modules/file_ingest"

  name          = local.name
  force_destroy = var.disposable
}

module "alb" {
  source = "../../modules/alb"

  name                = local.name
  vpc_id              = module.network.vpc_id
  subnet_ids          = module.network.public_subnet_ids
  target_port         = 8080
  certificate_arn     = var.certificate_arn
  deletion_protection = !var.disposable
}

module "database" {
  source = "../../modules/rds_postgres"

  name       = local.name
  vpc_id     = module.network.vpc_id
  subnet_ids = module.network.private_subnet_ids
  allowed_security_group_ids = {
    employee-api = module.employee_api.security_group_id
    sync-worker  = module.sync_worker.security_group_id
  }
  instance_class      = var.db_instance_class
  multi_az            = var.db_multi_az
  deletion_protection = !var.disposable
  skip_final_snapshot = var.disposable
}

resource "aws_ecs_cluster" "this" {
  name = local.name

  setting {
    name  = "containerInsights"
    value = "enabled"
  }
}

module "employee_api" {
  source = "../../modules/ecs_service"

  name           = "${local.name}-employee-api"
  cluster_arn    = aws_ecs_cluster.this.arn
  cluster_name   = aws_ecs_cluster.this.name
  vpc_id         = module.network.vpc_id
  subnet_ids     = module.network.private_subnet_ids
  image          = "${data.aws_ecr_repository.service["employee-api"].repository_url}:${var.image_tag}"
  cpu            = 512
  memory         = 1024
  container_port = 8080
  desired_count  = var.api_desired_count
  max_count      = var.api_max_count

  environment      = merge(local.common_environment, local.db_environment)
  secrets          = local.db_secrets
  secret_arns      = [local.db_secret_arn]
  target_group_arn = module.alb.target_group_arn
  ingress_security_group_ids = {
    alb = module.alb.security_group_id
  }

  depends_on = [module.alb]
}

module "sync_worker" {
  source = "../../modules/ecs_service"

  name           = "${local.name}-sync-worker"
  cluster_arn    = aws_ecs_cluster.this.arn
  cluster_name   = aws_ecs_cluster.this.name
  vpc_id         = module.network.vpc_id
  subnet_ids     = module.network.private_subnet_ids
  image          = "${data.aws_ecr_repository.service["sync-worker"].repository_url}:${var.image_tag}"
  cpu            = 512
  memory         = 1024
  container_port = 8081
  desired_count  = 1
  max_count      = 1

  environment = merge(local.common_environment, local.db_environment, {
    WORKER_QUEUE_URL = module.file_ingest.queue_url
  })
  secrets     = local.db_secrets
  secret_arns = [local.db_secret_arn]
  task_role_policies = {
    consume-employee-files = module.file_ingest.consumer_policy_json
  }
}

module "observability" {
  source = "../../modules/observability"

  name         = local.name
  alarm_email  = var.alarm_email
  cluster_name = aws_ecs_cluster.this.name
  service_names = {
    employee-api = module.employee_api.service_name
    sync-worker  = module.sync_worker.service_name
  }
  alb_arn_suffix          = module.alb.arn_suffix
  target_group_arn_suffix = module.alb.target_group_arn_suffix
  queue_name              = module.file_ingest.queue_name
  dlq_name                = module.file_ingest.dlq_name
  db_instance_identifier  = module.database.instance_identifier
}
