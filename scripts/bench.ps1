param(
    [int]$Users = 200,
    [int]$GoodsId = 1,
    [int]$Throttle = 50,
    [string]$BaseUrl = "http://localhost:8080"
)

Write-Host "1/3 准备 $Users 个用户 token ..."
$tokenList = @(1..$Users | ForEach-Object -Parallel {
    $u = "load$_"
    $body = @{ username = $u; password = "123456" } | ConvertTo-Json
    $r = $null
    try { $r = Invoke-RestMethod -Uri "$using:BaseUrl/api/auth/register" -Method Post -Body $body -ContentType "application/json" } catch {}
    if ($null -eq $r -or $r.code -ne 0) {
        try { $r = Invoke-RestMethod -Uri "$using:BaseUrl/api/auth/login" -Method Post -Body $body -ContentType "application/json" } catch {}
    }
    if ($null -ne $r -and $r.code -eq 0) { $r.data.token }
} -ThrottleLimit 20)
Write-Host "获取到 $($tokenList.Count) 个 token"

Write-Host "2/3 并发秒杀商品 $GoodsId ..."
$sw = [System.Diagnostics.Stopwatch]::StartNew()
$results = @($tokenList | ForEach-Object -Parallel {
    $token = $_
    $headers = @{ Authorization = "Bearer $token" }
    $st = [System.Diagnostics.Stopwatch]::StartNew()
    try {
        $r = Invoke-RestMethod -Uri "$using:BaseUrl/api/seckill/$using:GoodsId" -Method Post -Headers $headers
        $st.Stop()
        [pscustomobject]@{ code = $r.code; msg = $r.msg; ms = [math]::Round($st.Elapsed.TotalMilliseconds, 2) }
    } catch {
        $st.Stop()
        [pscustomobject]@{ code = 429; msg = "限流/错误"; ms = [math]::Round($st.Elapsed.TotalMilliseconds, 2) }
    }
} -ThrottleLimit $Throttle)
$sw.Stop()

$success = @($results | Where-Object { $_.code -eq 0 })
$busy    = @($results | Where-Object { $_.code -eq 429 })
$soldOut = @($results | Where-Object { $_.msg -eq "已售罄" })
$repeat  = @($results | Where-Object { $_.msg -eq "请勿重复抢购" })
$elapsed = $sw.Elapsed.TotalSeconds

function Pct($arr, $p) {
    $a = @($arr)
    if ($a.Count -eq 0) { return 0 }
    $sorted = @($a | Sort-Object)
    $idx = [math]::Ceiling($sorted.Count * $p / 100) - 1
    if ($idx -lt 0) { $idx = 0 }
    return $sorted[$idx]
}

Write-Host ""
Write-Host "===== 压测结果 ====="
Write-Host "总请求   : $($results.Count)"
Write-Host "成功受理 : $($success.Count)"
Write-Host "限流429  : $($busy.Count)"
Write-Host "已售罄   : $($soldOut.Count)"
Write-Host "重复下单 : $($repeat.Count)"
Write-Host "总耗时   : $([math]::Round($elapsed, 3)) s"
if ($elapsed -gt 0) {
    Write-Host "总吞吐   : $([math]::Round($results.Count / $elapsed, 1)) QPS"
    Write-Host "有效吞吐 : $([math]::Round($success.Count / $elapsed, 1)) QPS"
}
$lat = @($success | ForEach-Object { $_.ms })
Write-Host "成功延迟 P50/P95/P99 : $(Pct $lat 50) / $(Pct $lat 95) / $(Pct $lat 99) ms (样本 $($lat.Count))"
$allLat = @($results | ForEach-Object { $_.ms })
Write-Host "全部延迟 P50/P95/P99 : $(Pct $allLat 50) / $(Pct $allLat 95) / $(Pct $allLat 99) ms"
