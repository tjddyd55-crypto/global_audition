export type SelectOption = { value: string; label: string }

/** 검색창을 보여 줄 최소 항목 수. 국가·시간대처럼 긴 목록에서만 검색을 켠다. */
export const SELECT_SEARCH_THRESHOLD = 8

/** 라벨·값에 검색어가 들어간 항목만 남긴다(대소문자·앞뒤 공백 무시). */
export function filterSelectOptions(options: SelectOption[], query: string): SelectOption[] {
  const q = query.trim().toLocaleLowerCase()
  if (!q) return options
  return options.filter(
    (option) => option.label.toLocaleLowerCase().includes(q) || option.value.toLocaleLowerCase().includes(q),
  )
}

/** 현재 값에 해당하는 라벨. 값이 비었거나 목록에 없으면 null(placeholder 표시). */
export function selectedOptionLabel(options: SelectOption[], value: string): string | null {
  if (!value) return null
  return options.find((option) => option.value === value)?.label ?? value
}
