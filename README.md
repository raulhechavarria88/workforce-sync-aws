# Workforce Sync on AWS

Event-driven employee data synchronization, deployed to AWS with Terraform and GitHub Actions.

An upstream HR system drops CSV extracts into S3. Each upload raises an S3 event on SQS, a Spring Boot
worker on ECS Fargate imports the file into PostgreSQL (RDS), and a read API behind an Application Load
Balancer serves the synchronized employee records and the audit trail of every import.

```mermaid
flowchart LR
    HR[HR system] -- CSV upload --> S3[(S3 inbound bucket)]
    S3 -- ObjectCreated event --> SQS[[SQS queue]]
    SQS -- after 5 failed deliveries --> DLQ[[Dead-letter queue]]
    SQS --> W[sync-worker<br/>ECS Fargate]
    W -- GetObject --> S3
    W --> DB[(RDS PostgreSQL)]
    Client --> ALB[Application Load Balancer] --> API[employee-api<br/>ECS Fargate] --> DB
    CW[CloudWatch dashboard and alarms] -.-> SNS[SNS email]
```

## Highlights

| Area | What it shows |
|---|---|
| Java 21, Spring Boot 4 | Multi-module Maven build, virtual threads, records, sealed interfaces, RFC 9457 problem details |
| Reliable ingestion | Idempotent per S3 object version, last-writer-wins per employee, chunked transactions, row-level rejections, DLQ |
| Testing | Unit tests, Testcontainers integration tests (PostgreSQL and ElasticMQ), `terraform test` with mocked providers |
| Infrastructure as code | Seven reusable Terraform modules, remote state with native S3 locking, tflint |
| Security | GitHub OIDC (no stored AWS keys), private subnets, Secrets Manager injection, least-privilege task roles, TLS-only bucket policy |
| Operations | Structured JSON logs, CloudWatch dashboard, alarms for 5xx, unhealthy targets, DLQ backlog, queue age, CPU and storage |
| Cost awareness | No NAT gateway by default (VPC endpoints instead), a one-click destroy workflow |

## Repository layout

```
workforce-domain/   Shared JPA entities, repositories and Flyway migrations
employee-api/       REST API: employees and sync run history
sync-worker/        SQS consumer that imports CSV files from S3
terraform/
  bootstrap/        One-time: state bucket, ECR repositories, GitHub OIDC roles
  modules/          network, alb, ecs_service, rds_postgres, file_ingest, observability, github_oidc
  envs/dev/         The dev environment wiring the modules together
.github/workflows/  ci (build, test, lint, plan), deploy (push to main), destroy-dev (manual)
docker-compose.yml  Local stack: PostgreSQL, ElasticMQ and both services
docs/               Architecture decisions
```

## How an import works

1. A file such as `inbound/employees-2026-03-01.csv` lands in the bucket. S3 publishes an `ObjectCreated` event to SQS.
2. The worker long-polls SQS on a virtual thread and parses the event (keys are URL-decoded, `s3:TestEvent` is ignored).
3. A `sync_run` row is created for the bucket, key and ETag. If a completed run already exists, the message is a
   redelivery and is acknowledged without work.
4. The CSV is streamed and validated row by row. Valid rows are upserted in chunks of 500, each chunk in its own
   transaction. A row only overwrites an employee when its `updated_at` is newer than the stored value, so files
   processed out of order, or a retried file, never regress data.
5. Invalid rows are stored in `sync_rejection` with the line number and every reason, and the rest of the file
   continues. A file with the wrong header is marked `FAILED` and acknowledged, because retrying cannot fix it.
6. Any other failure (database outage, S3 error) leaves the message on the queue. SQS redelivers it after the
   visibility timeout and moves it to the dead-letter queue after five attempts, which raises an alarm.

CSV format:

```csv
employee_id,first_name,last_name,email,department,job_title,status,hire_date,termination_date,updated_at
E-1001,Ada,Lovelace,ada.lovelace@example.com,Engineering,Principal Engineer,ACTIVE,2019-03-04,,2026-03-01T10:00:00Z
```

`status` is one of `ACTIVE`, `ON_LEAVE` or `TERMINATED`; a terminated employee needs a `termination_date`.

## API

| Method and path | Description |
|---|---|
| `GET /api/v1/employees?department=&status=&page=&size=` | Paged employees, sorted by name (`size` up to 200) |
| `GET /api/v1/employees/{employeeId}` | One employee by upstream ID |
| `GET /api/v1/sync-runs?page=&size=` | Most recent imports first |
| `GET /api/v1/sync-runs/{id}` | One import with its rejected rows |
| `GET /actuator/health/readiness` | Readiness probe used by the load balancer |

## Run it locally

Requirements: JDK 21 and Docker.

```bash
./mvnw verify                        # unit and Testcontainers integration tests
docker compose up --build -d         # PostgreSQL, ElasticMQ, employee-api (8080), sync-worker (8081)
scripts/local-import.sh samples/employees.csv
curl -s localhost:8080/api/v1/sync-runs | jq
curl -s "localhost:8080/api/v1/employees?department=research" | jq
docker compose down -v
```

Locally the worker reads files from `./local-data/<bucket>/` instead of S3, and ElasticMQ stands in for SQS.
The sample file contains one invalid row on purpose, so the import shows four inserts and one rejection.

## Deploy to AWS

Everything below runs in your own AWS account and creates billable resources.

1. **Bootstrap once** with administrator credentials on your machine:

   ```bash
   cd terraform/bootstrap
   cp terraform.tfvars.example terraform.tfvars   # set github_repository = "<owner>/<repo>"
   terraform init && terraform apply
   ```

   This creates the state bucket, the ECR repositories and two IAM roles that GitHub Actions can assume through
   OIDC: a read-only plan role for pull requests and a deploy role for the `dev` GitHub environment. Keep the local
   `terraform.tfstate` of this stack somewhere safe.

2. **Configure GitHub**: create an environment named `dev` (optionally with required reviewers) and add these
   repository variables from the bootstrap outputs:

   | Variable | Value |
   |---|---|
   | `AWS_REGION` | e.g. `us-east-1` |
   | `TF_STATE_BUCKET` | `state_bucket_name` |
   | `AWS_PLAN_ROLE_ARN` | `github_plan_role_arn` |
   | `AWS_DEPLOY_ROLE_ARN` | `github_deploy_role_arn` |

   Until these variables exist, the plan and deploy jobs are skipped and CI still runs every other check.

3. **Push to `main`**. The deploy workflow runs CI, builds and pushes both images tagged with the commit SHA,
   applies `terraform/envs/dev` and smoke tests the API. The URL is printed as the `api_url` output.

4. **Import a file**:

   ```bash
   aws s3 cp samples/employees.csv "s3://$(terraform -chdir=terraform/envs/dev output -raw inbound_bucket)/inbound/employees.csv"
   ```

5. **Tear down** with the `destroy-dev` workflow (type `destroy-dev` to confirm). Bootstrap resources stay.

Optional `terraform/envs/dev` settings: `certificate_arn` enables HTTPS with an HTTP redirect, `alarm_email`
subscribes an address to alarms, and `enable_nat_gateway` adds general outbound internet access.

## Estimated dev cost

Approximate on-demand prices in us-east-1 for an environment that runs all month. Check the AWS pricing pages
before deploying; the free tier can reduce the database cost.

| Resource | Monthly |
|---|---|
| Two Fargate tasks, 0.5 vCPU and 1 GB each | ~$36 |
| Application Load Balancer | ~$17 |
| RDS PostgreSQL db.t4g.micro, 20 GB gp3 | ~$14 |
| Five interface VPC endpoints in one AZ | ~$37 |
| S3, SQS, ECR, CloudWatch, Secrets Manager | < $5 |

Destroying the environment when it is not in use brings the cost close to zero.

## Design decisions

See [docs/architecture.md](docs/architecture.md) for the reasoning behind SQS over Kafka, VPC endpoints over a
NAT gateway, shared ECR repositories and the import guarantees.
