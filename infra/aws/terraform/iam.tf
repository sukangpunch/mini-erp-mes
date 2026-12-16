# 서버의 IAM 역할. 키 없이 SSM 으로 접속받고, 이 프로젝트의 비밀번호 칸만 읽는다.
# 나중에 에이전트가 Bedrock 을 부를 때도 이 역할에 권한을 더한다(서버에 API 키를 두지 않는다)

data "aws_caller_identity" "current" {}

locals {
  parameter_path_arn = "arn:aws:ssm:${var.region}:${data.aws_caller_identity.current.account_id}:parameter/${var.project}"
}

data "aws_iam_policy_document" "ec2_assume" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["ec2.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "server" {
  name               = "${var.project}-server"
  assume_role_policy = data.aws_iam_policy_document.ec2_assume.json
}

# SSM Session Manager 로 들어오고, send-command 로 배포 스크립트를 돌리는 데 쓴다
resource "aws_iam_role_policy_attachment" "ssm_core" {
  role       = aws_iam_role.server.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore"
}

# 비밀번호는 Terraform 이 만들지 않는다. 상태 파일에 남지 않게 infra/aws/scripts/create-secrets.sh 가 넣는다
data "aws_iam_policy_document" "read_parameters" {
  statement {
    actions   = ["ssm:GetParametersByPath", "ssm:GetParameter", "ssm:GetParameters"]
    resources = [local.parameter_path_arn, "${local.parameter_path_arn}/*"]
  }

  # SSM 접속용 관리 정책(AmazonSSMManagedInstanceCore)이 파라미터 읽기를 모든 곳에 허용한다. 허용은 더해지므로
  # 위의 허용만으로는 좁혀지지 않는다. 이 프로젝트의 경로 밖은 거부로 막는다
  statement {
    sid           = "DenyOtherParameters"
    effect        = "Deny"
    actions       = ["ssm:GetParameter", "ssm:GetParameters", "ssm:GetParametersByPath", "ssm:GetParameterHistory"]
    not_resources = [local.parameter_path_arn, "${local.parameter_path_arn}/*"]
  }

  # SecureString 은 AWS 가 관리하는 기본 키(aws/ssm)로 암호화된다. SSM 을 거칠 때만 풀 수 있게 한다
  statement {
    actions   = ["kms:Decrypt"]
    resources = ["*"]

    condition {
      test     = "StringEquals"
      variable = "kms:ViaService"
      values   = ["ssm.${var.region}.amazonaws.com"]
    }
  }
}

resource "aws_iam_role_policy" "read_parameters" {
  name   = "read-${var.project}-parameters"
  role   = aws_iam_role.server.id
  policy = data.aws_iam_policy_document.read_parameters.json
}

resource "aws_iam_instance_profile" "server" {
  name = "${var.project}-server"
  role = aws_iam_role.server.name
}
