param(
    [string]$BaseUrl = "http://localhost:8080"
)

$ErrorActionPreference = "Stop"

function Invoke-Api {
    param(
        [Parameter(Mandatory = $true)][string]$Method,
        [Parameter(Mandatory = $true)][string]$Path,
        [AllowNull()]$Body
    )

    $uri = $BaseUrl.TrimEnd('/') + $Path
    $params = @{
        Method          = $Method
        Uri             = $uri
        ContentType     = 'application/json; charset=utf-8'
        UseBasicParsing = $true
    }
    if ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 10 -Compress
        $params.Body = [System.Text.Encoding]::UTF8.GetBytes($json)
    }

    $webResponse = Invoke-WebRequest @params
    if ($PSVersionTable.PSVersion.Major -lt 6) {
        # Windows PowerShell 5.1 对没有 charset 的 JSON 会按本地编码解析，这里直接按 UTF-8 解码字节流。
        $jsonText = [System.Text.Encoding]::UTF8.GetString($webResponse.RawContentStream.ToArray())
    } else {
        $jsonText = $webResponse.Content
    }
    if ([string]::IsNullOrWhiteSpace($jsonText)) {
        throw "接口没有返回数据: $Method $Path"
    }
    $response = $jsonText | ConvertFrom-Json
    if ($response.code -ne 0) {
        throw "接口失败 [$($response.code)]: $($response.message)"
    }
    return $response.data
}

try {
    Write-Host "步骤 1/5：创建问卷（含单选、多选、文本、评分题目）"
    $createBody = @{
        title       = "健康生活方式问卷（演示）"
        description = "由 scripts/demo.ps1 自动创建"
        questions   = @(
            @{
                title     = "您平均每天睡眠时长是多少？"
                type      = "SINGLE"
                required  = $true
                sortOrder = 1
                options   = @(
                    @{ content = "少于6小时" },
                    @{ content = "6-8小时" },
                    @{ content = "8小时以上" }
                )
            },
            @{
                title     = "您平时有哪些运动习惯？"
                type      = "MULTIPLE"
                required  = $true
                sortOrder = 2
                options   = @(
                    @{ content = "跑步" },
                    @{ content = "游泳" },
                    @{ content = "基本不运动" }
                )
            },
            @{
                title     = "您对健康管理还有什么建议？"
                type      = "TEXT"
                required  = $false
                sortOrder = 3
            },
            @{
                title     = "请给自己目前的健康状况打分"
                type      = "RATING"
                required  = $false
                sortOrder = 4
            }
        )
    }
    $questionnaireId = Invoke-Api -Method Post -Path "/api/questionnaires" -Body $createBody
    Write-Host "  问卷 id = $questionnaireId"

    Write-Host "步骤 2/5：查询问卷详情，取得题目和选项 id"
    $detail = Invoke-Api -Method Get -Path "/api/questionnaires/$questionnaireId"
    $single = $detail.questions | Where-Object { $_.type -eq "SINGLE" }
    $multiple = $detail.questions | Where-Object { $_.type -eq "MULTIPLE" }
    $text = $detail.questions | Where-Object { $_.type -eq "TEXT" }
    $rating = $detail.questions | Where-Object { $_.type -eq "RATING" }

    Write-Host "步骤 3/5：发布问卷"
    $published = Invoke-Api -Method Patch -Path "/api/questionnaires/$questionnaireId/status" -Body @{ status = 1 }
    Write-Host "  当前状态：$($published.status)（$($published.statusText)）"

    Write-Host "步骤 4/5：提交一份答卷"
    $answers = @(
        @{ questionId = $single.id; optionIds = @($single.options[0].id) },
        @{ questionId = $multiple.id; optionIds = @($multiple.options[0].id, $multiple.options[1].id) },
        @{ questionId = $text.id; textAnswer = "保证充足睡眠并坚持运动" },
        @{ questionId = $rating.id; textAnswer = "4" }
    )
    $submission = Invoke-Api -Method Post -Path "/api/questionnaires/$questionnaireId/submissions" -Body @{
        respondent = "演示用户"
        answers    = $answers
    }
    Write-Host "  作答记录 id = $($submission.id)"

    Write-Host "步骤 5/5：查询作答记录列表和详情"
    $page = Invoke-Api -Method Get -Path "/api/questionnaires/$questionnaireId/submissions?page=1&size=10"
    $recordDetail = Invoke-Api -Method Get -Path "/api/submissions/$($submission.id)"

    Write-Host ""
    Write-Host "演示完成："
    [PSCustomObject]@{
        问卷ID     = $questionnaireId
        问卷状态   = $published.statusText
        题目数量   = $detail.questions.Count
        作答记录数 = $page.total
        当前记录ID = $submission.id
        作答人     = $recordDetail.respondent
        答案条数   = $recordDetail.answers.Count
    } | Format-List

    Write-Host "作答详情："
    $recordDetail | ConvertTo-Json -Depth 10
}
catch {
    Write-Host "演示失败：$($_.Exception.Message)" -ForegroundColor Red
    Write-Host "请确认应用已在 $BaseUrl 启动，并已配置 MySQL。" -ForegroundColor Yellow
    exit 1
}
