/** 카탈로그 문구의 <strong>…</strong> 표시를 네이티브 Text 조각으로 나눈다. 다른 태그는 글자 그대로 둔다. */
export type StrongSegment = { text: string; strong: boolean }

export function strongSegments(input: string): StrongSegment[] {
  const out: StrongSegment[] = []
  const re = /<strong>([\s\S]*?)<\/strong>/g
  let last = 0
  let m: RegExpExecArray | null
  while ((m = re.exec(input)) !== null) {
    if (m.index > last) out.push({ text: input.slice(last, m.index), strong: false })
    if (m[1]) out.push({ text: m[1], strong: true })
    last = m.index + m[0].length
  }
  if (last < input.length) out.push({ text: input.slice(last), strong: false })
  return out
}
