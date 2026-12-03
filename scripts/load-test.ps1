param(
    [int]$Users = 200,
    [int]$GoodsId = 1,
    [int]$Throttle = 50,
    [string]$BaseUrl = "http://localhost:8080"
)

# 1. 准备用户 token（注册失败则改为登录）
Write-Host "1/2 准备 $Users 个用户 token ..."
$tokens = @()
for ($i = 1; $i -le $Users; $i++) {
    $u = "load$i"
    $pwd = "123456"
    $body = @{ username = $u; password = $pwd } | ConvertTo-Json
    $r = $null
    try {
        $r = Invoke-RestMethod -Uri "$BaseUrl/api/auth/register" -Method Post -Body $body -ContentType "application/json"
    } catch {}
    if ($null -eq $r -or $r.code -ne 0) {
        try {
            $r = Invoke-RestMethod -Uri "$BaseUrl/api/auth/login" -Method Post -Body $body -ContentType "application/json"
        } catch {}
    }
    if ($null -ne $r -and $r.code -eq 0) {
        $tokens += $r.data.token
    }
}
Write-Host "获取到 $($tokens.Count) 个 token"

# 2. 并发秒杀
Write-Host "2/2 并发秒杀商品 $GoodsId ..."
$results = $tokens | ForEach-Object -Parallel {
    $token = $_
    $headers = @{ Authorization = "Bearer $token" }
    try {
        $r = Invoke-RestMethod -Uri "$using:BaseUrl/api/seckill/$using:GoodsId" -Method Post -Headers $headers
        return @{ code = $r.code; msg = $r.msg }
    } catch {
        return @{ code = 429; msg = "限流/错误" }
    }
} -ThrottleLimit $Throttle

$success = ($results | Where-Object { $_.code -eq 0 }).Count
$busy = ($results | Where-Object { $_.code -eq 429 }).Count
$soldOut = ($results | Where-Object { $_.msg -eq "已售罄" }).Count
$repeat = ($results | Where-Object { $_.msg -eq "请勿重复抢购" }).Count

Write-Host ""
Write-Host "===== 压测结果 ====="
Write-Host "成功受理 : $success"
Write-Host "限流429  : $busy"
Write-Host "已售罄   : $soldOut"
Write-Host "重复下单 : $repeat"
Write-Host ""
Write-Host "验证不超卖："
Write-Host "  SELECT stock FROM t_goods WHERE id = $GoodsId;"
Write-Host "  SELECT COUNT(*) FROM t_seckill_order;"
