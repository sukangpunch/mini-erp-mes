# AWS 의 SSM Session Manager 를 대신한다(2026-12-16에 사용자가 정함). 무료다.
# infra/oci/scripts/ssh.sh 와 tunnel.sh 가 세션을 그때그때 열고 닫는다. 세션은 길어야 3시간이다
resource "oci_bastion_bastion" "main" {
  compartment_id               = oci_identity_compartment.main.id
  name                         = replace(var.project, "-", "")
  bastion_type                 = "STANDARD"
  target_subnet_id             = oci_core_subnet.public.id
  client_cidr_block_allow_list = var.bastion_client_cidrs
  max_session_ttl_in_seconds   = 10800

  freeform_tags = local.tags
}
