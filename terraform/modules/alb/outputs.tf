output "dns_name" {
  description = "Public DNS name of the load balancer."
  value       = aws_lb.this.dns_name
}

output "arn_suffix" {
  description = "ARN suffix used as the LoadBalancer dimension in CloudWatch metrics."
  value       = aws_lb.this.arn_suffix
}

output "security_group_id" {
  description = "Security group attached to the load balancer."
  value       = aws_security_group.alb.id
}

output "target_group_arn" {
  description = "Target group that the ECS service registers with."
  value       = aws_lb_target_group.this.arn
}

output "target_group_arn_suffix" {
  description = "ARN suffix used as the TargetGroup dimension in CloudWatch metrics."
  value       = aws_lb_target_group.this.arn_suffix
}

output "listener_arn" {
  description = "Listener that forwards to the target group; the ECS service must depend on it."
  value       = local.https_enabled ? aws_lb_listener.https[0].arn : aws_lb_listener.http_forward[0].arn
}
