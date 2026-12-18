# Architecture decisions

## 1. SQS with S3 event notifications instead of Kafka

S3 can publish object-created events straight to SQS, with no producer code to run. SQS gives at-least-once
delivery, visibility timeouts and a dead-letter queue with no brokers to operate, and it costs nothing when idle.
Amazon MSK would add a fixed hourly cost for a workload of a few files a day. The consumer is isolated in
`SqsQueueConsumer`, so moving to Kafka later only replaces that class.

## 2. Idempotency and ordering

SQS can deliver a message more than once, and HR systems can resend or reorder extracts. Two rules make imports
safe to repeat:

- A `sync_run` is unique per bucket, key and ETag. A completed run short-circuits redeliveries of the same object
  version, while a new upload of the same key (new ETag) is imported again.
- An employee row is only overwritten by a snapshot with a newer `updated_at`. Replaying an old file, or a retry
  of a partially committed file, leaves current data untouched.

Concurrent imports that touch the same employee are protected by the unique key on `external_id` and optimistic
locking (`@Version`). The losing message fails and is retried.

## 3. Chunked transactions

Rows are committed in chunks (`worker.batch-size`, 500 by default) so a large file does not hold one long
transaction or keep every entity in memory. Because of rule 2, a file that fails halfway can simply be retried.

## 4. Permanent versus transient failures

A file with the wrong header can never succeed, so it is recorded as `FAILED` and its message is acknowledged
instead of cycling through retries into the dead-letter queue. Infrastructure errors are transient: the message
stays on the queue and is retried, and only repeated failures reach the dead-letter queue and its alarm.

## 5. Private subnets with VPC endpoints instead of a NAT gateway

Tasks run in private subnets without public IPs. The services only talk to AWS APIs, so an S3 gateway endpoint
(free) and interface endpoints for ECR, CloudWatch Logs, Secrets Manager and SQS cover every dependency. In dev the
interface endpoints live in one availability zone to halve their cost; production should use every zone. A NAT
gateway remains available through `enable_nat_gateway`.

## 6. Credentials

- The RDS master password is generated and rotated by RDS in Secrets Manager (`manage_master_user_password`).
  ECS injects it at start-up through the execution role, so it never appears in Terraform variables, the task
  definition or GitHub.
- GitHub Actions assumes IAM roles through OIDC. The deploy role is limited to the `dev` GitHub environment, and
  its IAM permissions only cover roles named `<project>-<env>-*`, so it cannot modify its own permissions.
- Follow-up for production: a dedicated least-privilege database user for the API instead of the master user.

## 7. Shared, immutable images

ECR repositories live in the bootstrap stack and are shared by all environments. Tags are immutable git SHAs, so
promoting a build to another environment deploys exactly the image that was tested.

## 8. Schema ownership

Flyway migrations live in `workforce-domain` and run on start-up of both services. Flyway serializes concurrent
runs with a database lock, and Hibernate validates the schema (`ddl-auto: validate`) so a mismatch fails fast.
