from app.graph.nodes import remove_pending_confirmation_suffix


def test_remove_pending_confirmation_suffix_after_resume():
    source = (
        "风险分析正文。"
        "\n\n系统已准备写操作确认：确认创建40件补货草稿。"
        "当前尚未创建补货计划，必须人工批准后才会创建 DRAFT 草稿。"
    )
    assert remove_pending_confirmation_suffix(source) == "风险分析正文。"


def test_keep_normal_answer_unchanged():
    source = "普通只读分析回答。"
    assert remove_pending_confirmation_suffix(source) == source
