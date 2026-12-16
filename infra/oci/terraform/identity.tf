# 이 프로젝트만의 구획. 계정에 있는 다른 리소스를 건드리지 않고, 권한과 예산을 이 구획으로 좁힌다
resource "oci_identity_compartment" "main" {
  compartment_id = var.tenancy_ocid
  name           = var.project
  description    = "mini-erp-mes server, network, vault and bastion"
  # destroy 로 지울 수 있게 한다. 끄면 Terraform 상태에서만 빠지고 구획은 남는다
  enable_delete = true

  freeform_tags = local.tags
}

# 서버 자신의 신분증(instance principal). 이 구획의 서버만 들어간다. 서버에 API 키를 두지 않는다
resource "oci_identity_dynamic_group" "server" {
  compartment_id = var.tenancy_ocid
  name           = "${var.project}-server"
  description    = "Instances in the mini-erp-mes compartment"
  matching_rule  = "ALL {instance.compartment.id = '${oci_identity_compartment.main.id}'}"

  freeform_tags = local.tags
}

resource "oci_identity_policy" "server" {
  compartment_id = var.tenancy_ocid
  name           = "${var.project}-server"
  description    = "Let the mini-erp-mes server read its vault secrets and run agent commands"

  statements = [
    # 비밀번호는 Terraform 이 만들지 않는다. infra/oci/scripts/create-secrets.sh 가 이 Vault 에 넣고 서버가 읽는다
    "Allow dynamic-group ${oci_identity_dynamic_group.server.name} to read secret-family in compartment id ${oci_identity_compartment.main.id} where target.vault.id = '${oci_kms_vault.main.id}'",
    # 배포와 공장 켜기, 멈추기를 Run Command 로 받는다. 자기 앞으로 온 명령만 받는다
    "Allow dynamic-group ${oci_identity_dynamic_group.server.name} to use instance-agent-command-execution-family in compartment id ${oci_identity_compartment.main.id} where request.instance.id = target.instance.id",
  ]

  freeform_tags = local.tags
}
