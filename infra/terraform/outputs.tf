output "instance_id" {
  description = "SSM 으로 들어갈 때 쓴다: aws ssm start-session --target <이 값>"
  value       = aws_instance.server.id
}

output "region" {
  description = "SSM 명령에 --region 으로 넘긴다"
  value       = var.region
}
