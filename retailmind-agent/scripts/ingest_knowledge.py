from app.config import get_settings
from app.retrieval.knowledge import KnowledgeRepository


if __name__ == "__main__":
    settings = get_settings()
    repository = KnowledgeRepository(settings)
    print(repository.ensure_index(force=True))
