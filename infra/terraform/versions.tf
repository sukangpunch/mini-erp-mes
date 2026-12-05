# 버전은 2026-12-05에 Terraform Registry에서 확인했다
terraform {
  required_version = "~> 1.15.8"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "6.75.0"
    }
  }

  # 상태 파일은 이 폴더에만 둔다(커밋하지 않음). 이미지 자동 배포를 붙일 때 S3 로 옮긴다(2026-12-05에 사용자가 정함)
}

provider "aws" {
  region = var.region

  default_tags {
    tags = {
      Project   = var.project
      ManagedBy = "terraform"
    }
  }
}
