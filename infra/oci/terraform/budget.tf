# 무료 한도 안이면 0원이므로 1달러를 넘으면 무엇인가 무료 한도를 벗어난 것이다(2026-12-16에 사용자가 정함).
# 주소는 terraform.tfvars 에 적는다. 비워 두면 만들지 않는다. 예산은 테넌시에 두고 이 구획만 본다
resource "oci_budget_budget" "monthly" {
  count = var.budget_email == null ? 0 : 1

  compartment_id = var.tenancy_ocid
  display_name   = "${var.project}-monthly"
  amount         = var.monthly_budget_usd
  reset_period   = "MONTHLY"
  target_type    = "COMPARTMENT"
  targets        = [oci_identity_compartment.main.id]

  freeform_tags = local.tags
}

resource "oci_budget_alert_rule" "actual" {
  count = var.budget_email == null ? 0 : 1

  budget_id      = oci_budget_budget.monthly[0].id
  display_name   = "${replace(var.project, "-", "")}actual"
  type           = "ACTUAL"
  threshold      = 100
  threshold_type = "PERCENTAGE"
  recipients     = var.budget_email
  message        = "mini-erp-mes spent more than the monthly budget. Something left the Always Free limits."
}
