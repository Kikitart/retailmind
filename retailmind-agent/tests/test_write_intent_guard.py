from app.graph.nodes import resolve_write_intent


def test_explicit_prepare_draft_overrides_llm_inventory_intent():
    intent, prepare, source = resolve_write_intent(
        "分析杭州滨江店薯片番茄味70g未来7天库存风险，并准备补货草稿",
        "INVENTORY_ANALYSIS",
        False,
    )
    assert intent == "REPLENISHMENT_PLAN"
    assert prepare is True
    assert source == "explicit_write"


def test_explicit_no_write_blocks_draft_even_if_model_requests_it():
    intent, prepare, source = resolve_write_intent(
        "分析库存风险，不创建草稿",
        "REPLENISHMENT_PLAN",
        True,
    )
    assert intent == "INVENTORY_ANALYSIS"
    assert prepare is False
    assert source == "explicit_no_write"


def test_plain_analysis_remains_read_only():
    intent, prepare, source = resolve_write_intent(
        "分析杭州滨江店未来7天库存风险",
        "INVENTORY_ANALYSIS",
        False,
    )
    assert intent == "INVENTORY_ANALYSIS"
    assert prepare is False
    assert source == "read_only"
