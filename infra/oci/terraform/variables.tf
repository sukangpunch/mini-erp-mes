variable "region" {
  description = "OCI 계정의 홈 리전. 무료 ARM 서버는 홈 리전에서만 만든다(2026-12-16에 사용자가 정함)"
  type        = string
  default     = "ap-osaka-1"
}

variable "oci_profile" {
  description = "~/.oci/config 에서 쓸 프로필의 이름"
  type        = string
  default     = "DEFAULT"
}

variable "tenancy_ocid" {
  description = "테넌시의 OCID. 이 프로젝트의 구획을 그 바로 아래에 만들고 예산도 거기에 단다. terraform.tfvars 에 적는다(커밋하지 않음)"
  type        = string
}

variable "project" {
  description = "리소스 이름, 구획 이름, Vault 비밀 이름의 앞머리"
  type        = string
  default     = "mini-erp-mes"
}

variable "ocpus" {
  description = "Ampere A1 의 CPU 수. 유료(Pay As You Go) 계정의 무료 한도(OCPU 4, 메모리 24GB)를 한 대에 다 준다(2026-12-16에 사용자가 정함). 넘으면 1달러 예산 알림이 온다"
  type        = number
  default     = 4
}

variable "memory_gb" {
  description = "Ampere A1 의 메모리(GB). 위와 같은 까닭으로 무료 한도를 다 준다"
  type        = number
  default     = 24
}

variable "image_id" {
  description = <<-EOT
    Oracle Linux 9.8 aarch64 (2026.11.20). Run Command 와 Bastion 을 쓰는 Oracle Cloud Agent 가 미리 들어 있다.
    2026-12-16에 docs.oracle.com/en-us/iaas/images 의 ap-osaka-1 값에서 확인했다. 리전마다 OCID 가 다르다.
    최신을 늘 따라가게 하면 새 이미지가 나올 때마다 서버를 새로 만들자고 해 고정한다. 바꾸면 서버를 새로 만든다
  EOT
  type        = string
  default     = "ocid1.image.oc1.ap-osaka-1.aaaaaaaartzker62t3k5aeoalfggdilqimlkk2wr7bykvwa77kvejy5jsztq"
}

variable "boot_volume_gb" {
  description = "이미지 약 3GB 와 Oracle 데이터(사이클 로그가 쌓이면 수 GB)를 담는다. 무료 한도는 합쳐서 200GB 다(2026-12-16에 사용자가 정함)"
  type        = number
  default     = 100
}

variable "fault_domain" {
  description = <<-EOT
    서버를 둘 장애 도메인(FAULT-DOMAIN-1~3). 비우면 Oracle 이 고른다.
    오사카는 가용 영역이 하나라, 자리가 없을 때 장애 도메인을 바꿔 가며 시도한다. 서버를 만든 뒤 바꾸면 서버를 새로 만든다
  EOT
  type        = string
  default     = null
}

variable "vcn_cidr" {
  description = "이 프로젝트만의 VCN"
  type        = string
  default     = "10.30.0.0/16"
}

variable "ssh_public_key_path" {
  description = "서버의 opc 계정과 Bastion 세션에 쓸 공개 키. Bastion 을 거쳐서만 닿으므로 인터넷에서 22번으로 들어올 수는 없다"
  type        = string
  default     = "~/.ssh/id_ed25519.pub"
}

variable "bastion_client_cidrs" {
  description = <<-EOT
    Bastion 에 세션을 열 수 있는 곳. 세션을 만들 때 OCI 의 API 키 인증과 SSH 키가 다시 필요해 넓게 둔다.
    집의 IP 가 바뀔 때마다 고치지 않으려는 것이다. 서버의 문은 이 값과 관계없이 Bastion 에게만 열린다
  EOT
  type        = list(string)
  default     = ["0.0.0.0/0"]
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
  description = "알림을 받을 월 예산. 무료 한도 안이면 0원이므로, 넘으면 무엇인가 무료 한도를 벗어난 것이다(2026-12-16에 사용자가 정함)"
  type        = number
  default     = 1
}
