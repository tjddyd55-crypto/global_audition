/** 클립보드 쓰기가 끝난 뒤에만 복사 성공으로 본다. */
export async function copyInviteLink(
  link: string,
  writeText: (value: string) => void | Promise<void>,
): Promise<boolean> {
  if (!link.trim()) return false
  await writeText(link)
  return true
}
