mock_provider "aws" {
  mock_data "aws_caller_identity" {
    defaults = {
      account_id = "123456789012"
    }
  }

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
  name = "wfs-dev"
}

# apply against the mock provider so computed ARNs (used by the redrive policy) are known.
run "bucket_queue_and_notification" {
  command = apply

  assert {
    condition     = aws_s3_bucket.inbound.bucket == "wfs-dev-inbound-123456789012-us-east-1"
    error_message = "Bucket name should be unique per account and region."
  }

  assert {
    condition     = jsondecode(aws_sqs_queue.events.redrive_policy).maxReceiveCount == 5
    error_message = "Messages should move to the dead-letter queue after five failed deliveries."
  }

  assert {
    condition     = aws_s3_bucket_notification.inbound.queue[0].filter_prefix == "inbound/" && aws_s3_bucket_notification.inbound.queue[0].filter_suffix == ".csv"
    error_message = "Only CSV files under inbound/ should trigger imports."
  }

  assert {
    condition     = aws_s3_bucket_public_access_block.inbound.restrict_public_buckets
    error_message = "Public access must be blocked."
  }
}
