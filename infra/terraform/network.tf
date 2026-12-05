# 이 프로젝트만의 VPC 와 공개 서브넷 하나(2026-12-05에 사용자가 정함).
# 서버는 들어오는 접속을 받지 않고, 나가는 연결(SSM 통로, GHCR 에서 이미지 받기, 저장소 받기)만 쓴다.
# 사설 서브넷과 NAT 는 두지 않는다. NAT 는 월 40달러쯤으로 서버보다 비싸다

data "aws_availability_zones" "available" {
  state = "available"
}

resource "aws_vpc" "main" {
  cidr_block           = var.vpc_cidr
  enable_dns_support   = true
  enable_dns_hostnames = true

  tags = { Name = var.project }
}

resource "aws_internet_gateway" "main" {
  vpc_id = aws_vpc.main.id

  tags = { Name = var.project }
}

resource "aws_subnet" "public" {
  vpc_id            = aws_vpc.main.id
  cidr_block        = cidrsubnet(var.vpc_cidr, 8, 1)
  availability_zone = data.aws_availability_zones.available.names[0]
  # 나가는 연결에 공인 IP 가 필요하다. 들어오는 접속이 없어 고정 IP(EIP)는 도메인을 붙일 때 둔다
  map_public_ip_on_launch = true

  tags = { Name = "${var.project}-public" }
}

resource "aws_route_table" "public" {
  vpc_id = aws_vpc.main.id

  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.main.id
  }

  tags = { Name = "${var.project}-public" }
}

resource "aws_route_table_association" "public" {
  subnet_id      = aws_subnet.public.id
  route_table_id = aws_route_table.public.id
}

# 들어오는 규칙이 없다. 접속은 SSM 으로 한다(2026-12-05에 사용자가 정함). 브로커와 DB 는 밖에 드러나지 않는다
resource "aws_security_group" "server" {
  name        = "${var.project}-server"
  description = "No inbound. Outbound only for SSM, GHCR and GitHub"
  vpc_id      = aws_vpc.main.id

  tags = { Name = "${var.project}-server" }
}

resource "aws_vpc_security_group_egress_rule" "all" {
  security_group_id = aws_security_group.server.id
  description       = "Outbound to the internet"
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "-1"
}
