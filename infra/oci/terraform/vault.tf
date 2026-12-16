# 비밀번호와 이미지 이름을 두는 금고(2026-12-16에 사용자가 정함). 비밀 자체는 Terraform 이 만들지 않는다.
# 상태 파일에 남지 않게 infra/oci/scripts/create-secrets.sh 와 push-images.sh 가 넣는다.
# DEFAULT 금고와 SOFTWARE 키는 무료다. 지우면 바로 사라지지 않고 7일 넘게 기다린 뒤 지워진다
resource "oci_kms_vault" "main" {
  compartment_id = oci_identity_compartment.main.id
  display_name   = var.project
  vault_type     = "DEFAULT"

  freeform_tags = local.tags
}

resource "oci_kms_key" "main" {
  compartment_id      = oci_identity_compartment.main.id
  display_name        = var.project
  management_endpoint = oci_kms_vault.main.management_endpoint
  protection_mode     = "SOFTWARE"

  key_shape {
    algorithm = "AES"
    length    = 32
  }

  freeform_tags = local.tags
}
