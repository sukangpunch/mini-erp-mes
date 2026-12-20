# 서버는 세 대다(app, db, agent). 무료 Ampere A1 의 한 대에 4 OCPU 자리를 잡지 못해 작은 서버로 나눴다(2026-12-16에 사용자가 정함).
# 서버마다의 크기와 자리는 var.servers 에 있다. 세 대의 합이 무료 한도(OCPU 4, 메모리 24GB, 부트 볼륨 200GB) 안이어야 한다

data "oci_identity_availability_domains" "all" {
  compartment_id = var.tenancy_ocid
}

resource "oci_core_instance" "server" {
  for_each = var.servers

  compartment_id      = oci_identity_compartment.main.id
  availability_domain = data.oci_identity_availability_domains.all.availability_domains[0].name
  fault_domain        = each.value.fault_domain
  display_name        = "${var.project}-${each.key}"
  shape               = "VM.Standard.A1.Flex"

  shape_config {
    ocpus         = each.value.ocpus
    memory_in_gbs = each.value.memory_gb
  }

  source_details {
    source_type             = "image"
    source_id               = var.image_id
    boot_volume_size_in_gbs = each.value.boot_volume_gb
  }

  create_vnic_details {
    subnet_id        = oci_core_subnet.public.id
    assign_public_ip = true
    hostname_label   = each.key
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
    # 처음 켤 때만 돈다. 디스크를 늘리고 Docker 와 OCI CLI 를 설치한다. start_stack 인 서버는 저장소를 받아 infra/server/up.sh oci 도 돌린다.
    # 금고와 구획의 OCID 는 비밀이 아니다. 서버가 어느 금고를 읽을지 알도록 넘긴다
    user_data = base64encode(templatefile("${path.module}/user_data.sh.tftpl", {
      project        = var.project
      region         = var.region
      compartment_id = oci_identity_compartment.main.id
      vault_id       = oci_kms_vault.main.id
      repo_url       = var.repo_url
      repo_ref       = var.repo_ref
      start_stack    = each.value.start_stack
    }))
  }

  # Oracle 데이터는 부트 볼륨의 Docker 볼륨에 있어 서버를 새로 만들면 사라진다. 지금은 사라져도 된다(2026-12-05에 사용자가 정함).
  # 이미지(image_id)를 바꾸면 서버를 새로 만든다
  preserve_boot_volume = false

  freeform_tags = local.tags

  lifecycle {
    # 세 대는 OCI CLI 로 먼저 만들고 가져왔다(#197). 그때의 시작 스크립트는 이 템플릿과 달라, 비교하면 서버를 새로 만들자고 한다.
    # 시작 스크립트는 처음 켤 때만 도므로, 템플릿을 고쳐도 떠 있는 서버는 그대로 두고 새로 만드는 서버에만 쓴다.
    # SSH 공개 키(ssh_authorized_keys)도 함께 무시된다. 키를 바꾸면 apply 로는 서버에 닿지 않으므로, 서버의 ~opc/.ssh/authorized_keys 에 Run Command 로 직접 더한다
    ignore_changes = [metadata]
  }
}
