# 이 프로젝트만의 VCN 과 공개 서브넷 하나. 서버는 인터넷에서 들어오는 접속을 받지 않고,
# 나가는 연결(GHCR 에서 이미지 받기, 저장소 받기, OCI 의 API)만 쓴다. 들어가기는 Bastion 을 거친다(2026-12-16에 사용자가 정함)

resource "oci_core_vcn" "main" {
  compartment_id = oci_identity_compartment.main.id
  display_name   = var.project
  cidr_blocks    = [var.vcn_cidr]
  dns_label      = "minierp"

  freeform_tags = local.tags
}

resource "oci_core_internet_gateway" "main" {
  compartment_id = oci_identity_compartment.main.id
  vcn_id         = oci_core_vcn.main.id
  display_name   = var.project

  freeform_tags = local.tags
}

resource "oci_core_route_table" "public" {
  compartment_id = oci_identity_compartment.main.id
  vcn_id         = oci_core_vcn.main.id
  display_name   = "${var.project}-public"

  route_rules {
    destination       = "0.0.0.0/0"
    destination_type  = "CIDR_BLOCK"
    network_entity_id = oci_core_internet_gateway.main.id
  }

  freeform_tags = local.tags
}

locals {
  public_subnet_cidr = cidrsubnet(var.vcn_cidr, 8, 1)
}

# 들어오는 규칙은 서브넷 안에서의 22번 하나뿐이다. Bastion 의 끝점이 이 서브넷에 있고, 서브넷에는 서버와 Bastion 만 둔다.
# Bastion 의 IP 로 좁히면 Bastion → 서브넷 → 보안 목록 → Bastion 으로 서로를 기다리게 된다.
# 브로커와 DB 와 core 는 서버의 127.0.0.1 에만 열려 밖에 드러나지 않는다
resource "oci_core_security_list" "server" {
  compartment_id = oci_identity_compartment.main.id
  vcn_id         = oci_core_vcn.main.id
  display_name   = "${var.project}-server"

  ingress_security_rules {
    description = "SSH only from inside the subnet (the bastion endpoint)"
    protocol    = "6"
    source      = local.public_subnet_cidr

    tcp_options {
      min = 22
      max = 22
    }
  }

  egress_security_rules {
    description = "Outbound to the internet"
    protocol    = "all"
    destination = "0.0.0.0/0"
  }

  freeform_tags = local.tags
}

resource "oci_core_subnet" "public" {
  compartment_id    = oci_identity_compartment.main.id
  vcn_id            = oci_core_vcn.main.id
  display_name      = "${var.project}-public"
  cidr_block        = local.public_subnet_cidr
  dns_label         = "public"
  route_table_id    = oci_core_route_table.public.id
  security_list_ids = [oci_core_security_list.server.id]
  # 나가는 연결에 공인 IP 가 필요하다. 들어오는 접속이 없어 고정 IP 는 도메인을 붙일 때 둔다
  prohibit_public_ip_on_vnic = false

  freeform_tags = local.tags
}
