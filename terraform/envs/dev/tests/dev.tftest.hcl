# Plans the whole dev environment against a mocked AWS provider: no credentials or network needed.
mock_provider "aws" {
  mock_data "aws_availability_zones" {
    defaults = {
      names = ["us-east-1a", "us-east-1b", "us-east-1c"]
    }
  }

  mock_data "aws_region" {
    defaults = {
      region = "us-east-1"
    }
  }

  mock_data "aws_caller_identity" {
    defaults = {
      account_id = "123456789012"
    }
  }

  mock_data "aws_ecr_repository" {
    defaults = {
      repository_url = "123456789012.dkr.ecr.us-east-1.amazonaws.com/wfs/service"
    }
  }

  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }

  mock_data "aws_vpc" {
    defaults = {
      cidr_block = "10.20.0.0/16"
    }
  }
}

variables {
  image_tag = "0123456789abcdef"
}

run "plans_the_dev_environment" {
  command = plan

  assert {
    condition     = length(module.network.private_subnet_ids) == 2
    error_message = "Dev should span two availability zones."
  }

  assert {
    condition     = module.employee_api.service_name == "wfs-dev-employee-api" && module.sync_worker.service_name == "wfs-dev-sync-worker"
    error_message = "Service names should follow the <project>-<env>-<service> convention used by the deploy role's IAM scope."
  }

  assert {
    condition     = output.inbound_bucket == "wfs-dev-inbound-123456789012-us-east-1"
    error_message = "The inbound bucket name should be derived from the account and region."
  }
}

run "rejects_invalid_image_tags" {
  command = plan

  variables {
    image_tag = "not a tag"
  }

  expect_failures = [var.image_tag]
}
