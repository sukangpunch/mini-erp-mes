# 서버 한 대에 Compose 로 전체를 띄운다(2026-12-05에 사용자가 정함). 커지면 DB 부터 나눈다.
# RDS for Oracle 은 서울에 19c 만 있어 23ai 의 BOOLEAN, VECTOR 를 쓰는 스키마가 돌지 않는다

resource "aws_instance" "server" {
  ami                    = var.ami_id
  instance_type          = var.instance_type
  subnet_id              = aws_subnet.public.id
  vpc_security_group_ids = [aws_security_group.server.id]
  iam_instance_profile   = aws_iam_instance_profile.server.name

  # 처음 켤 때만 돈다. Docker 를 설치하고 저장소를 받아 infra/server/up.sh aws 를 돌린다.
  # 바꾸면 서버를 새로 만든다. 새로 만들지 않으면 서버를 멈췄다 켜기만 하고 이 스크립트는 다시 돌지 않는다
  user_data_replace_on_change = true
  user_data = templatefile("${path.module}/user_data.sh.tftpl", {
    project  = var.project
    region   = var.region
    repo_url = var.repo_url
    repo_ref = var.repo_ref
  })

  root_block_device {
    volume_type = "gp3"
    volume_size = var.root_volume_gb
    encrypted   = true
  }

  # 서버 안의 메타데이터는 토큰을 받아야 읽게 한다(IMDSv2)
  metadata_options {
    http_tokens = "required"
    # 컨테이너에서 메타데이터에 닿으려면 한 단계를 더 건넌다. 1 이면 에이전트 컨테이너가 IAM 역할로 Bedrock 을 부르지 못한다
    http_put_response_hop_limit = 2
  }

  # Oracle 데이터는 이 디스크의 Docker 볼륨에 있어 서버를 새로 만들면 사라진다. 지금은 사라져도 된다(2026-12-05에 사용자가 정함).
  # 이미지(ami_id)나 시작 스크립트를 바꾸면 서버를 새로 만든다. 클라우드를 옮길 때나 에이전트를 붙인 뒤 데이터를 지키는 구조를 다시 정한다
  tags = { Name = var.project }
}
