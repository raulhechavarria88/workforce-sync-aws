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
  name                  = "wfs"
  github_repository     = "octo-org/workforce-sync-aws"
  deploy_environments   = ["dev"]
  state_bucket_arn      = "arn:aws:s3:::wfs-tfstate-123456789012-us-east-1"
  managed_name_prefixes = ["wfs-dev-"]
}

run "deploy_role_cannot_manage_itself" {
  command = plan

  assert {
    condition     = !startswith(aws_iam_role.deploy.name, "wfs-dev-")
    error_message = "The deploy role must not fall inside the IAM prefix it is allowed to manage."
  }

  assert {
    condition     = length(aws_iam_openid_connect_provider.github) == 1
    error_message = "The OIDC provider should be created by default."
  }
}

run "reuses_an_existing_oidc_provider" {
  command = plan

  variables {
    create_oidc_provider = false
  }

  assert {
    condition     = length(aws_iam_openid_connect_provider.github) == 0
    error_message = "No provider should be created when one already exists."
  }
}

run "rejects_malformed_repository_names" {
  command = plan

  variables {
    github_repository = "not-a-repository"
  }

  expect_failures = [var.github_repository]
}
