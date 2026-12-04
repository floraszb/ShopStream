$ErrorActionPreference = "Stop"

function Wait-ForOrderStatus {
    param(
        [long]$OrderId,
        [string]$ExpectedStatus,
        [int]$TimeoutSeconds = 30
    )

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        Start-Sleep -Seconds 2
        $result = Invoke-RestMethod -Uri "http://localhost:8080/api/orders/$OrderId"
        if ($result.status -eq $ExpectedStatus) {
            return $result
        }
        if ($result.status -ne "PENDING") {
            throw "Order $OrderId finished with unexpected status '$($result.status)'. Expected '$ExpectedStatus'."
        }
    } while ((Get-Date) -lt $deadline)

    throw "Order $OrderId did not reach '$ExpectedStatus' within $TimeoutSeconds seconds."
}

Write-Host "1/2 - Testing successful stock reservation..." -ForegroundColor Cyan

$product = Invoke-RestMethod -Method Post `
    -Uri "http://localhost:8080/api/products" `
    -ContentType "application/json" `
    -Body '{"name":"ShopStream Smoke Test Product","description":"Temporary test product","category":"Test","price":12.50,"stock":10}'

$orderBody = ConvertTo-Json -InputObject @(
    [pscustomobject]@{ productId = $product.id; quantity = 2 }
) -Compress

$order = Invoke-RestMethod -Method Post `
    -Uri "http://localhost:8080/api/orders" `
    -ContentType "application/json" `
    -Body $orderBody

if ($order.status -ne "PENDING") {
    throw "New order should initially be PENDING, but was '$($order.status)'."
}

$confirmedOrder = Wait-ForOrderStatus -OrderId $order.id -ExpectedStatus "CONFIRMED"
$productAfterOrder = Invoke-RestMethod -Uri "http://localhost:8080/api/products/$($product.id)"

if ($productAfterOrder.stock -ne 8) {
    throw "Expected stock 8 after ordering 2 units; got $($productAfterOrder.stock)."
}

Write-Host "PASS: Order $($confirmedOrder.id) became CONFIRMED; stock decreased from 10 to 8." -ForegroundColor Green

Write-Host "2/2 - Testing insufficient-stock rejection..." -ForegroundColor Cyan

$lowStockProduct = Invoke-RestMethod -Method Post `
    -Uri "http://localhost:8080/api/products" `
    -ContentType "application/json" `
    -Body '{"name":"ShopStream Rejection Test Product","description":"Temporary test product","category":"Test","price":5.00,"stock":1}'

$rejectedOrderBody = ConvertTo-Json -InputObject @(
    [pscustomobject]@{ productId = $lowStockProduct.id; quantity = 2 }
) -Compress

$rejectedOrder = Invoke-RestMethod -Method Post `
    -Uri "http://localhost:8080/api/orders" `
    -ContentType "application/json" `
    -Body $rejectedOrderBody

$finalRejectedOrder = Wait-ForOrderStatus -OrderId $rejectedOrder.id -ExpectedStatus "REJECTED"
$lowStockAfterOrder = Invoke-RestMethod -Uri "http://localhost:8080/api/products/$($lowStockProduct.id)"

if ($lowStockAfterOrder.stock -ne 1) {
    throw "Rejected order must not change stock. Expected 1; got $($lowStockAfterOrder.stock)."
}

Write-Host "PASS: Order $($finalRejectedOrder.id) became REJECTED; stock remained 1." -ForegroundColor Green
Write-Host "All ShopStream Step 1-2 smoke tests passed." -ForegroundColor Green
