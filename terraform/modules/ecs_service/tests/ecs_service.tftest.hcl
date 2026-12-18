mock_provider "aws" {
  mock_data "aws_region" {
    defaults = {
      region = "us-east-1"
    }
  }

  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

variables {
  name           = "test-api"
  cluster_arn    = "arn:aws:ecs:us-east-1:123456789012:cluster/test"
  cluster_name   = "test"
  vpc_id         = "vpc-12345678"
  subnet_ids     = ["subnet-aaaa1111"]
  image          = "123456789012.dkr.ecr.us-east-1.amazonaws.com/wfs/employee-api:abc123"
  container_port = 8080
  environment    = { DB_URL = "jdbc:postgresql://db:5432/workforce" }
  secrets        = { DB_PASSWORD = "arn:aws:secretsmanager:us-east-1:123456789012:secret:db-AbCdEf:password::" }
  secret_arns    = ["arn:aws:secretsmanager:us-east-1:123456789012:secret:db-AbCdEf"]
}

run "worker_style_service_without_load_balancer_or_autoscaling" {
  command = plan

  assert {
    condition     = length(aws_ecs_service.this.load_balancer) == 0
    error_message = "No load balancer should be attached without a target group."
  }

  assert {
    condition     = length(aws_appautoscaling_target.this) == 0
    error_message = "Autoscaling must stay off when max_count equals desired_count."
  }

  assert {
    condition     = jsondecode(aws_ecs_task_definition.this.container_definitions)[0].secrets[0].name == "DB_PASSWORD"
    error_message = "Secrets must be injected from Secrets Manager, not plain environment variables."
  }

  assert {
    condition     = length(aws_iam_role_policy.execution_secrets) == 1
    error_message = "The execution role needs read access to the referenced secrets."
  }

  assert {
    condition     = aws_ecs_service.this.deployment_circuit_breaker[0].rollback
    error_message = "Failed deployments must roll back automatically."
  }
}

run "api_style_service_with_load_balancer_and_autoscaling" {
  command = plan

  variables {
    target_group_arn           = "arn:aws:elasticloadbalancing:us-east-1:123456789012:targetgroup/test/abc"
    ingress_security_group_ids = { alb = "sg-12345678" }
    desired_count              = 1
    max_count                  = 3
  }

  assert {
    condition     = length(aws_ecs_service.this.load_balancer) == 1
    error_message = "The service should register with the target group."
  }

  assert {
    condition     = aws_appautoscaling_target.this[0].max_capacity == 3
    error_message = "Autoscaling should use max_count as its ceiling."
  }

  assert {
    condition     = length(aws_vpc_security_group_ingress_rule.app) == 1
    error_message = "Only the load balancer should reach the container port."
  }
}
