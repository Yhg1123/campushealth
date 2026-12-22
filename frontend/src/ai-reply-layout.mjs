// 【前端】【智能候诊】将模型回复拆成适合消息气泡阅读的段落与列表。
// 旧的候诊消息可能把几个问题写在同一行。只在句首或标点后识别编号，保留体温等小数。
const itemStart = /(?:^|(?<=[：:；;。！？!?]))\s*([（(]\d{1,2}[)）]|\d{1,2}(?:[、)）]|[.．](?!\d))|[①-⑩]|[•\-] (?=\S))\s*/gu
const newTopic = /^(?:若|如有|如遇|如出现|如果|一旦|请补充|接下来|下一步|建议|后续|另外|同时|注意|请注意|温馨提示)/u

// 按原句排版，不改动问诊原文。流式回复也按已收到的标点分段。
export function layoutAiReply(text) {
  const parts = []
  function append(text, marker = '') {
    let paragraph = ''
    let count = 0
    for (const sentence of text.trim().split(/(?<=[。！？!?])(?![。！？!?」”’）])/u)) {
      if (paragraph && (count >= 2 || paragraph.length >= 48 || newTopic.test(sentence.trimStart()))) {
        parts.push({ marker, text: paragraph.trim() })
        paragraph = marker = ''
        count = 0
      }
      paragraph += sentence
      count++
    }
    if (paragraph || marker) parts.push({ marker, text: paragraph.trim() })
  }

  for (const line of String(text ?? '').split(/\r\n?|\n/u)) {
    let start = 0
    let marker = ''
    for (const match of line.matchAll(itemStart)) {
      append(line.slice(start, match.index), marker)
      start = match.index + match[0].length
      marker = match[1].trim()
    }
    append(line.slice(start), marker)
  }
  return parts
}
