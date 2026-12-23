"""CampusCore FastAPI Configuration — Engineered by EDWARD TSEMI YONIWO."""
from pydantic_settings import BaseSettings


class Settings(BaseSettings):
    db_user: str = "campuscore"
    db_password: str
    db_name: str = "campuscore"
    db_host: str = "127.0.0.1"
    db_port: int = 5432
    # Set on Cloud Run (e.g., my-project:northamerica-northeast1:campuscore-pg)
    cloud_sql_connection_name: str | None = None

    jwt_secret_key: str
    jwt_algorithm: str = "HS256"
    jwt_expire_minutes: int = 60
    cors_origins: str = "http://localhost:5173"

    @property
    def database_url(self) -> str:
        if self.cloud_sql_connection_name:
            socket_dir = f"/cloudsql/{self.cloud_sql_connection_name}"
            return (
                f"postgresql+asyncpg://{self.db_user}:{self.db_password}"
                f"@/{self.db_name}?host={socket_dir}"
            )
        return (
            f"postgresql+asyncpg://{self.db_user}:{self.db_password}"
            f"@{self.db_host}:{self.db_port}/{self.db_name}"
        )


settings = Settings()