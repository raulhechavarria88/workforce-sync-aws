output "plan_role_arn" {
  description = "Role for read-only Terraform plans from pull requests and main."
  value       = aws_iam_role.plan.arn
}

output "deploy_role_arn" {
  description = "Role for image pushes and Terraform applies from protected GitHub environments."
  value       = aws_iam_role.deploy.arn
}
