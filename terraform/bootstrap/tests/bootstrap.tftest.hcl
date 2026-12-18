mock_provider "aws" {
  mock_data "aws_caller_identity" {
    defaults = {
      account_id = "123456789012"
    }
  }

  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

variables {
  github_repository = "octo-org/workforce-sync-aws"
}

run "creates_state_bucket_repositories_and_roles" {
  command = plan

  assert {
    condition     = aws_s3_bucket.state.bucket == "wfs-tfstate-123456789012-us-east-1"
    error_message = "Unexpected state bucket name."
  }

  assert {
    condition     = toset(keys(aws_ecr_repository.service)) == toset(["employee-api", "sync-worker"])
    error_message = "Each service needs an ECR repository."
  }

  assert {
    condition     = aws_ecr_repository.service["employee-api"].image_tag_mutability == "IMMUTABLE"
    error_message = "Image tags must be immutable so a SHA always means the same image."
  }
}
