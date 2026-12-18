mock_provider "aws" {
  mock_data "aws_vpc" {
    defaults = {
      cidr_block = "10.20.0.0/16"
    }
  }
}

variables {
  name        = "test"
  vpc_id      = "vpc-12345678"
  subnet_ids  = ["subnet-aaaa1111", "subnet-bbbb2222"]
  target_port = 8080
}

run "http_only_without_certificate" {
  command = plan

  assert {
    condition     = length(aws_lb_listener.http_forward) == 1 && length(aws_lb_listener.https) == 0 && length(aws_lb_listener.http_redirect) == 0
    error_message = "Without a certificate the load balancer should forward plain HTTP."
  }

  assert {
    condition     = keys(aws_vpc_security_group_ingress_rule.web) == ["80-0.0.0.0/0"]
    error_message = "Only port 80 should be open without a certificate."
  }

  assert {
    condition     = aws_lb_target_group.this.health_check[0].path == "/actuator/health/readiness"
    error_message = "The target group should use the Spring Boot readiness probe."
  }
}

run "https_with_redirect_when_certificate_is_set" {
  command = plan

  variables {
    certificate_arn = "arn:aws:acm:us-east-1:123456789012:certificate/test"
  }

  assert {
    condition     = length(aws_lb_listener.https) == 1 && length(aws_lb_listener.http_redirect) == 1 && length(aws_lb_listener.http_forward) == 0
    error_message = "With a certificate, HTTP should redirect to HTTPS."
  }

  assert {
    condition     = length(aws_vpc_security_group_ingress_rule.web) == 2
    error_message = "Ports 80 and 443 should both be open."
  }
}
