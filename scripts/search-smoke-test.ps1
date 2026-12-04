$ErrorActionPreference = "Stop"

function Wait-ForSearchResult {
    param(
        [string]$Query,
        [string]$ExpectedId,
        [bool]$ShouldExist = $true,
        [int]$TimeoutSeconds = 45
    )

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    $encoded = [uri]::EscapeDataString($Query)
    do {
        Start-Sleep -Seconds 2
        $response = Invoke-RestMethod -Uri "http://localhost:8080/api/search?q=$encoded&page=0&size=20"
        $found = @($response.content | Where-Object { [string]$_.id -eq $ExpectedId }).Count -gt 0
        if ($found -eq $ShouldExist) {
            return $response
        }
    } while ((Get-Date) -lt $deadline)

    throw "Search result expectation was not met for '$Query' / product $ExpectedId."
}

Write-Host "1/4 - Create a product and wait for Kafka indexing..." -ForegroundColor Cyan
$token = "SearchSmoke$([guid]::NewGuid().ToString('N').Substring(0,8))"
$product = Invoke-RestMethod -Method Post `
    -Uri "http://localhost:8080/api/products" `
    -ContentType "application/json" `
    -Body (@{
        name = "$token Keyboard"
        description = "Wireless mechanical keyboard for search indexing test"
        category = "SearchSmoke"
        price = 49.99
        stock = 12
    } | ConvertTo-Json -Compress)

$null = Wait-ForSearchResult -Query $token -ExpectedId ([string]$product.id) -ShouldExist $true
Write-Host "PASS: ProductCreated reached Elasticsearch." -ForegroundColor Green

Write-Host "2/4 - Check category and price filters..." -ForegroundColor Cyan
$filtered = Invoke-RestMethod -Uri "http://localhost:8080/api/search?q=$([uri]::EscapeDataString($token))&category=SearchSmoke&minPrice=40&maxPrice=60&page=0&size=20"
if (@($filtered.content | Where-Object { [string]$_.id -eq [string]$product.id }).Count -ne 1) {
    throw "Expected product was not returned by the combined category/price filters."
}
Write-Host "PASS: Text, category and price filters work together." -ForegroundColor Green

Write-Host "3/4 - Update product details and wait for re-indexing..." -ForegroundColor Cyan
$null = Invoke-RestMethod -Method Put `
    -Uri "http://localhost:8080/api/products/$($product.id)" `
    -ContentType "application/json" `
    -Body (@{
        name = "$token Updated Keyboard"
        description = "Updated searchable description"
        category = "UpdatedSearchSmoke"
        price = 59.99
        stock = 8
    } | ConvertTo-Json -Compress)

$null = Wait-ForSearchResult -Query "$token Updated" -ExpectedId ([string]$product.id) -ShouldExist $true
Write-Host "PASS: ProductUpdated refreshed the Elasticsearch document." -ForegroundColor Green

Write-Host "4/4 - Delete product and wait for removal from index..." -ForegroundColor Cyan
Invoke-RestMethod -Method Delete -Uri "http://localhost:8080/api/products/$($product.id)" | Out-Null
$null = Wait-ForSearchResult -Query $token -ExpectedId ([string]$product.id) -ShouldExist $false
Write-Host "PASS: ProductDeleted removed the Elasticsearch document." -ForegroundColor Green
Write-Host "All ShopStream Step 3 search smoke tests passed." -ForegroundColor Green
