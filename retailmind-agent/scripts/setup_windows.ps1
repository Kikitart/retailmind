$ErrorActionPreference = "Stop"

Write-Host "[1/4] Checking Python..."
python --version
python -c "import sys; print(sys.executable)"

Write-Host "[2/4] Installing dependencies..."
python -m pip install -r requirements-dev.txt

Write-Host "[3/4] Preparing .env..."
if (-not (Test-Path .env)) {
    Copy-Item .env.example .env
    Write-Host "Created .env from .env.example. Please edit DeepSeek and service addresses."
} else {
    Write-Host ".env already exists; it was not overwritten."
}

Write-Host "[4/4] Running unit tests..."
python -m pytest
