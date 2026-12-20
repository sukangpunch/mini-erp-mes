output "region" {
  description = "OCI CLI 의 --region 으로 넘긴다"
  value       = var.region
}

output "compartment_id" {
  description = "Run Command 와 Vault 비밀을 이 구획에 만든다"
  value       = oci_identity_compartment.main.id
}

output "instance_ids" {
  description = "서버의 역할(app, db, agent)마다 Run Command 의 대상"
  value       = { for k, s in oci_core_instance.server : k => s.id }
}

output "private_ips" {
  description = "서버의 역할마다 Bastion 세션이 닿을 사설 IP"
  value       = { for k, s in oci_core_instance.server : k => s.private_ip }
}

output "bastion_id" {
  description = "infra/oci/scripts/ssh.sh 와 tunnel.sh 가 세션을 여는 Bastion"
  value       = oci_bastion_bastion.main.id
}

output "vault_id" {
  description = "create-secrets.sh 와 push-images.sh 가 비밀을 넣는 금고"
  value       = oci_kms_vault.main.id
}

output "key_id" {
  description = "비밀을 암호화하는 키"
  value       = oci_kms_key.main.id
}
