# 서버 한 대에 Compose 로 전체를 띄운다(2026-12-05에 사용자가 정함). 커지면 DB 부터 나눈다.
# 무료 Ampere A1 의 한도를 한 대에 다 준다(2026-12-16에 사용자가 정함)

data "oci_identity_availability_domains" "all" {
  compartment_id = var.tenancy_ocid
}

resource "oci_core_instance" "server" {
  compartment_id      = oci_identity_compartment.main.id
  availability_domain = data.oci_identity_availability_domains.all.availability_domains[0].name
  fault_domain        = var.fault_domain
  display_name        = var.project
  shape               = "VM.Standard.A1.Flex"

  shape_config {
    ocpus         = var.ocpus
    memory_in_gbs = var.memory_gb
  }

  source_details {
    source_type             = "image"
    source_id               = var.image_id
    boot_volume_size_in_gbs = var.boot_volume_gb
  }

  create_vnic_details {
    subnet_id        = oci_core_subnet.public.id
    assign_public_ip = true
    hostname_label   = "server"
  }

  # 배포와 공장 켜기, 멈추기는 Run Command 로 보낸다. 기본으로 켜져 있지 않을 수 있어 켠다
  agent_config {
    plugins_config {
      name          = "Compute Instance Run Command"
      desired_state = "ENABLED"
    }
  }

  metadata = {
    ssh_authorized_keys = file(pathexpand(var.ssh_public_key_path))
    # 처음 켤 때만 돈다. Docker 와 OCI CLI 를 설치하고 저장소를 받아 infra/server/up.sh oci 를 돌린다.
    # 금고와 구획의 OCID 는 비밀이 아니다. 서버가 어느 금고를 읽을지 알도록 넘긴다
    user_data = base64encode(templatefile("${path.module}/user_data.sh.tftpl", {
      project        = var.project
      region         = var.region
      compartment_id = oci_identity_compartment.main.id
      vault_id       = oci_kms_vault.main.id
      repo_url       = var.repo_url
      repo_ref       = var.repo_ref
    }))
  }

  # Oracle 데이터는 부트 볼륨의 Docker 볼륨에 있어 서버를 새로 만들면 사라진다. 지금은 사라져도 된다(2026-12-05에 사용자가 정함).
  # 이미지(image_id)나 시작 스크립트를 바꾸면 서버를 새로 만든다
  preserve_boot_volume = false

  freeform_tags = local.tags
}
