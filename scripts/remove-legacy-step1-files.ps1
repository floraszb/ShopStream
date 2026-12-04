$ErrorActionPreference = "Stop"

# The first uploaded project contained an old Spring Initializr module at the
# repository root and duplicate copies of three classes in legacy package paths.
# Remove only those known stale paths; keep the current service sources and .git.
$legacyPaths = @(
    "src",
    "HELP.md",
    "product-service/src/main/java/com/shopstream/config/KafkaTopicConfig.java",
    "product-service/src/main/java/com/shopstream/model/ProcessedOrder.java",
    "product-service/src/main/java/com/shopstream/repository/ProcessedOrderRepository.java",
    "target",
    "product-service/target",
    "order-service/target",
    "notification-service/target",
    "search-service/target"
)

foreach ($relativePath in $legacyPaths) {
    $fullPath = Join-Path (Get-Location) $relativePath
    if (Test-Path -LiteralPath $fullPath) {
        Remove-Item -LiteralPath $fullPath -Recurse -Force
        Write-Host "Removed legacy path: $relativePath" -ForegroundColor Yellow
    }
}

Write-Host "Legacy duplicate cleanup finished. Current service sources and .git were preserved." -ForegroundColor Green
