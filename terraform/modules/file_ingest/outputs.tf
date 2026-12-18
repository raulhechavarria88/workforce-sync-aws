output "bucket_name" {
  description = "Bucket that receives HR extract files."
  value       = aws_s3_bucket.inbound.bucket
}

output "bucket_arn" {
  description = "ARN of the inbound bucket."
  value       = aws_s3_bucket.inbound.arn
}

output "queue_url" {
  description = "URL of the queue that receives object-created notifications."
  value       = aws_sqs_queue.events.id
}

output "queue_name" {
  description = "Name of the notification queue."
  value       = aws_sqs_queue.events.name
}

output "dlq_name" {
  description = "Name of the dead-letter queue."
  value       = aws_sqs_queue.dlq.name
}

output "consumer_policy_json" {
  description = "IAM policy document with the least privileges needed to consume events and read files."
  value       = data.aws_iam_policy_document.consumer.json
}
