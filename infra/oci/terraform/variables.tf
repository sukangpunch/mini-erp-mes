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

variable "image_id" {
  description = <<-EOT
    Oracle Linux 9.8 aarch64 (2026.11.20). Run Command 와 Bastion 을 쓰는 Oracle Cloud Agent 가 미리 들어 있다.
    2026-12-16에 docs.oracle.com/en-us/iaas/images 의 ap-osaka-1 값에서 확인했다. 리전마다 OCID 가 다르다.
    최신을 늘 따라가게 하면 새 이미지가 나올 때마다 서버를 새로 만들자고 해 고정한다. 바꾸면 서버를 새로 만든다
  EOT
  type        = string
  default     = "ocid1.image.oc1.ap-osaka-1.aaaaaaaartzker62t3k5aeoalfggdilqimlkk2wr7bykvwa77kvejy5jsztq"
}

variable "servers" {
  description = <<-EOT
    서버마다의 크기와 자리. 키가 서버의 역할이고 OCI 의 이름(mini-erp-mes-{키})과 호스트 이름이 된다.
    한 대에 4 OCPU 자리를 잡지 못해 세 대로 나눴다(2026-12-16에 사용자가 정함). app 은 1/6 으로 잡은 뒤 2/12 로 키웠다(2026-12-18).
    합이 유료(Pay As You Go) 계정의 무료 한도(OCPU 4, 메모리 24GB, 부트 볼륨 200GB) 안이어야 한다(2026-12-16에 사용자가 정함). 넘으면 1달러 예산 알림이 온다.
    장애 도메인은 자리가 난 곳이다. 오사카는 가용 영역이 하나라 자리가 없을 때 장애 도메인을 바꿔 가며 시도한다. 만든 뒤 바꾸면 서버를 새로 만든다.
    부트 볼륨은 늘릴 수만 있고 줄일 수 없다. start_stack 인 서버는 처음 켤 때 저장소를 받아 infra/server/up.sh oci 로 Compose 전체를 띄운다
  EOT
  type = map(object({
    ocpus          = number
    memory_gb      = number
    fault_domain   = string
    boot_volume_gb = number
    start_stack    = bool
  }))
  default = {
    app   = { ocpus = 2, memory_gb = 12, fault_domain = "FAULT-DOMAIN-1", boot_volume_gb = 50, start_stack = true }
    db    = { ocpus = 1, memory_gb = 6, fault_domain = "FAULT-DOMAIN-2", boot_volume_gb = 50, start_stack = false }
    agent = { ocpus = 1, memory_gb = 6, fault_domain = "FAULT-DOMAIN-1", boot_volume_gb = 50, start_stack = false }
  }

  validation {
    condition = (
      sum([for s in values(var.servers) : s.ocpus]) <= 4 &&
      sum([for s in values(var.servers) : s.memory_gb]) <= 24 &&
      sum([for s in values(var.servers) : s.boot_volume_gb]) <= 200
    )
    error_message = "서버의 합이 무료 한도(OCPU 4, 메모리 24GB, 부트 볼륨 200GB)를 넘는다."
  }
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
