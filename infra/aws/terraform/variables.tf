variable "region" {
  description = "Bedrock 호출을 확인한 서울 리전"
  type        = string
  default     = "ap-northeast-2"
}

variable "project" {
  description = "리소스 이름과 SSM 파라미터 경로의 앞머리"
  type        = string
  default     = "mini-erp-mes"
}

variable "instance_type" {
  description = "ARM, 메모리 8GB. 맥에서 만든 이미지와 계열이 같고, 옮길 곳(Oracle Cloud 무료 서버)도 ARM 이다(2026-12-05에 사용자가 정함)"
  type        = string
  default     = "t4g.large"
}

variable "ami_id" {
  description = <<-EOT
    Amazon Linux 2023 ARM. SSM 에이전트가 미리 들어 있다. 2026-12-05에 SSM 의 최신 값에서 확인했다.
    최신을 늘 따라가게 하면 새 이미지가 나올 때마다 서버를 새로 만들자고 해 고정한다. 바꾸면 서버를 새로 만든다.
    최신 값: aws ssm get-parameter --name /aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-arm64
  EOT
  type        = string
  default     = "ami-0ab4e372791777198"
}

variable "root_volume_gb" {
  description = "이미지 약 3GB 와 Oracle 데이터(사이클 로그가 쌓이면 수 GB)를 담는다"
  type        = number
  default     = 40
}

variable "vpc_cidr" {
  description = "이 프로젝트만의 VPC. 계정에 있는 다른 VPC(10.0.0.0/16)와 겹치지 않게 한다"
  type        = string
  default     = "10.30.0.0/16"
}

variable "repo_url" {
  description = "서버가 Compose 파일과 시작 스크립트를 받아 오는 공개 저장소"
  type        = string
  default     = "https://github.com/sukangpunch/mini-erp-mes.git"
}

variable "repo_ref" {
  description = "서버가 받아 올 브랜치"
  type        = string
  default     = "main"
}

variable "budget_email" {
  description = "월 예산을 넘으면 알림을 받을 주소. 비워 두면 예산 알림을 만들지 않는다. terraform.tfvars 에 적는다(커밋하지 않음)"
  type        = string
  default     = null
}

variable "monthly_budget_usd" {
  description = "알림을 받을 월 예산. 서버 약 61달러, 디스크와 공인 IP 약 7달러를 더한 추정에 여유를 둔다"
  type        = number
  default     = 80
}
