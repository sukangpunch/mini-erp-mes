# TFLint 의 규칙. VS Code 의 TFLint 확장과 CI(.github/workflows/ci-infra.yml)가 같은 파일을 본다(2026-12-05에 사용자가 정함).
# 처음 한 번: tflint --init
config {
  call_module_type = "local"
}

# Terraform 언어 자체의 규칙. recommended 에 이름 규칙, 버전 고정, 쓰지 않는 선언 등을 더한다
plugin "terraform" {
  enabled = true
  preset  = "all"
}

# TFLint 의 공식 규칙 묶음은 AWS, Azure, Google 뿐이라 OCI 는 없다. 없는 값의 실수는 terraform validate 와 plan 이 잡는다

# 모듈을 쓰지 않는 작은 구성이라 파일마다 나눈 구조를 강제하지 않는다
rule "terraform_standard_module_structure" {
  enabled = false
}
