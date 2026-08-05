from app.models.schemas import AgentContext, ChatRequest


def test_chat_request_aliases():
    request = ChatRequest(
        message="测试",
        context={"storeId": 1, "productId": 2, "horizonDays": 7},
    )
    assert request.context.store_id == 1
    assert request.context.product_id == 2
    assert request.thread_id.startswith("rm-")
