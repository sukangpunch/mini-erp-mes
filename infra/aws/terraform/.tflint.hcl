# TFLint 의 규칙. VS Code 의 TFLint 확장과 CI(.github/workflows/ci-infra.yml)가 같은 파일을 본다(2026-12-05에 사용자가 정함).
# 버전은 2026-12-05에 GitHub 릴리스에서 확인했다. 처음 한 번: tflint --init
config {
  call_module_type = "local"
}

# Terraform 언어 자체의 규칙. recommended 에 이름 규칙, 버전 고정, 쓰지 않는 선언 등을 더한다
plugin "terraform" {
  enabled = true
  preset  = "all"
}

# AWS 의 규칙. 없는 인스턴스 종류나 잘못된 값처럼 plan 전에는 드러나지 않는 실수를 잡는다
plugin "aws" {
  enabled = true
  version = "0.50.0"
  source  = "github.com/terraform-linters/tflint-ruleset-aws"
}

# 모듈을 쓰지 않는 작은 구성이라 파일마다 나눈 구조를 강제하지 않는다
rule "terraform_standard_module_structure" {
  enabled = false
}
