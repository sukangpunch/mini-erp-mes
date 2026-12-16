# 버전은 2026-12-16에 Terraform Registry 에서 확인했다
terraform {
  required_version = "~> 1.15.8"

  required_providers {
    oci = {
      source  = "oracle/oci"
      version = "9.16.0"
    }
  }

  # 상태 파일은 이 폴더에만 둔다(커밋하지 않음). 이미지 자동 배포를 붙일 때 Object Storage 로 옮긴다(2026-12-05에 사용자가 정함)
}

# 내 컴퓨터의 ~/.oci/config 에서 API 키로 붙는다. 키와 OCID 는 저장소에 두지 않는다
provider "oci" {
  region              = var.region
  config_file_profile = var.oci_profile
}

locals {
  # OCI 는 태그를 provider 에서 한 번에 달 수 없어 리소스마다 붙인다
  tags = {
    Project   = var.project
    ManagedBy = "terraform"
  }
}
