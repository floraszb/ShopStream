$ErrorActionPreference = 'Stop'
$base = 'http://localhost:8080'

function Get-CartQuantity {
    param(
        [Parameter(Mandatory = $true)] $Cart,
        [Parameter(Mandatory = $true)] [string] $ProductId
    )

    $items = $Cart.items
    if ($null -eq $items) { return 0 }

    # Some PowerShell versions deserialize JSON objects as dictionaries;
    # Windows PowerShell 5.1 usually returns PSCustomObject.
    if ($items -is [System.Collections.IDictionary]) {
        if ($items.Contains($ProductId)) { return [int]$items[$ProductId] }
        foreach ($key in $items.Keys) {
            if ([string]$key -eq $ProductId) { return [int]$items[$key] }
        }
        return 0
    }

    # Also tolerate an array-shaped representation should the serializer change.
    if ($items -is [System.Collections.IEnumerable] -and $items -isnot [string]) {
        foreach ($entry in $items) {
            if ($null -ne $entry.productId -and [string]$entry.productId -eq $ProductId) {
                return [int]$entry.quantity
            }
        }
    }

    $property = @($items.PSObject.Properties) |
        Where-Object { [string]$_.Name -ceq $ProductId } |
        Select-Object -First 1
    if ($null -ne $property) { return [int]$property.Value }
    return 0
}

function Get-CartItemCount {
    param([Parameter(Mandatory = $true)] $Cart)
    $items = $Cart.items
    if ($null -eq $items) { return 0 }
    if ($items -is [System.Collections.IDictionary]) { return $items.Count }
    if ($items -is [System.Collections.IEnumerable] -and $items -isnot [string]) {
        return @($items).Count
    }
    return @($items.PSObject.Properties).Count
}

function Write-CartDiagnostics {
    param([string]$Message, $Cart = $null)
    Write-Host "FAIL: $Message" -ForegroundColor Red
    if ($null -ne $Cart) {
        Write-Host 'Cart response (raw object):' -ForegroundColor Yellow
        $Cart | ConvertTo-Json -Depth 20 | Write-Host
    }
    Write-Host 'Cart service logs:' -ForegroundColor Yellow
    docker compose logs --tail=120 cart-service
    Write-Host 'Gateway logs:' -ForegroundColor Yellow
    docker compose logs --tail=80 api-gateway
    throw $Message
}

Write-Host '1/4 - Check gateway and X-Request-Id propagation...' -ForegroundColor Cyan
$requestId = "shopstream-smoke-$([guid]::NewGuid().ToString('N').Substring(0,12))"
$response = Invoke-WebRequest -UseBasicParsing -Uri "$base/api/products" -Headers @{ 'X-Request-Id' = $requestId }
if ([string]$response.Headers['X-Request-Id'] -ne $requestId) {
    throw 'Gateway did not echo the supplied X-Request-Id header.'
}
Write-Host 'PASS: Gateway responds and propagates X-Request-Id.' -ForegroundColor Green

Write-Host '2/4 - Create a product for the cart checkout test...' -ForegroundColor Cyan
$token = "CartSmoke$([guid]::NewGuid().ToString('N').Substring(0,8))"
$productBody = @{
    name = "$token Product"
    description = 'Cart checkout smoke test'
    category = 'CartSmoke'
    price = 3.50
    stock = 20
} | ConvertTo-Json -Compress
$product = Invoke-RestMethod -Method Post -Uri "$base/api/products" -ContentType 'application/json' -Body $productBody
if ($null -eq $product.id) { throw 'Product creation did not return an ID.' }
$productId = [string]$product.id
Write-Host "PASS: Created product ID $productId." -ForegroundColor Green

$userId = "cart-smoke-$([guid]::NewGuid().ToString('N').Substring(0,10))"
$cartItemBody = @{ productId = [long]$product.id; quantity = 2 } | ConvertTo-Json -Compress

Write-Host '3/4 - Exercise cart add, quantity update and removal...' -ForegroundColor Cyan
$addResponse = Invoke-RestMethod -Method Post -Uri "$base/api/carts/$userId/items" -ContentType 'application/json' -Body $cartItemBody
$cart = Invoke-RestMethod -Method Get -Uri "$base/api/carts/$userId"
$actualQuantity = Get-CartQuantity -Cart $cart -ProductId $productId
if ($actualQuantity -ne 2) {
    Write-Host 'POST response:' -ForegroundColor Yellow
    $addResponse | ConvertTo-Json -Depth 20 | Write-Host
    Write-CartDiagnostics -Message "Cart add expected quantity 2 but GET returned $actualQuantity. This output distinguishes API persistence from the PowerShell assertion." -Cart $cart
}
Write-Host 'PASS: Cart add persisted quantity 2 in Redis.' -ForegroundColor Green

$null = Invoke-RestMethod -Method Put -Uri "$base/api/carts/$userId/items/$productId`?quantity=4"
$cart = Invoke-RestMethod -Method Get -Uri "$base/api/carts/$userId"
$actualQuantity = Get-CartQuantity -Cart $cart -ProductId $productId
if ($actualQuantity -ne 4) {
    Write-CartDiagnostics -Message "Cart quantity update expected 4 but GET returned $actualQuantity." -Cart $cart
}
Write-Host 'PASS: Cart quantity update persisted quantity 4.' -ForegroundColor Green

$cart = Invoke-RestMethod -Method Delete -Uri "$base/api/carts/$userId/items/$productId"
if ((Get-CartItemCount -Cart $cart) -ne 0) {
    Write-CartDiagnostics -Message 'Cart item removal did not empty the cart.' -Cart $cart
}
Write-Host 'PASS: Cart item removal works.' -ForegroundColor Green

Write-Host '4/4 - Checkout through Feign and verify cart is cleared...' -ForegroundColor Cyan
$null = Invoke-RestMethod -Method Post -Uri "$base/api/carts/$userId/items" -ContentType 'application/json' -Body $cartItemBody
$order = Invoke-RestMethod -Method Post -Uri "$base/api/carts/$userId/checkout"
if ($null -eq $order.id) { throw 'Checkout did not return an order ID.' }
if ($order.status -notin @('PENDING', 'CONFIRMED')) {
    throw "Checkout returned unexpected order status: $($order.status)."
}
$cartAfterCheckout = Invoke-RestMethod -Uri "$base/api/carts/$userId"
if ((Get-CartItemCount -Cart $cartAfterCheckout) -ne 0) {
    Write-CartDiagnostics -Message 'Cart was not cleared after the order service accepted checkout.' -Cart $cartAfterCheckout
}
Write-Host "PASS: Checkout created order $($order.id) ($($order.status)) and cleared the cart." -ForegroundColor Green
Write-Host 'All Step 4-5 cart/gateway smoke tests passed.' -ForegroundColor Green
