import { useMemo, useState } from 'react'
import { FlatList, Modal, Pressable, StyleSheet, Text, TextInput, View } from 'react-native'
import { SafeAreaView } from 'react-native-safe-area-context'
import { useTranslation } from 'react-i18next'
import { colors, radius, space, touch } from '../theme/tokens'
import { filterSelectOptions, selectedOptionLabel, SELECT_SEARCH_THRESHOLD, type SelectOption } from './selectOptions'

type Props = {
  label: string
  value: string
  options: SelectOption[]
  onChange: (value: string) => void
  /** 값이 없을 때 보여 줄 문구. 지정하면 목록 맨 위에 "선택 안 함" 항목으로도 쓴다. */
  placeholder: string
  allowEmpty?: boolean
  testID?: string
}

/**
 * 선택형 필드: 라벨 + 테두리 있는 값 행 + ▾ + 눌림 상태.
 * 누르면 하단 시트 목록을 열고, 긴 목록(국가·시간대)은 검색창을 함께 보여 준다.
 */
export function SelectField({ label, value, options, onChange, placeholder, allowEmpty = true, testID }: Props) {
  const { t } = useTranslation()
  const [open, setOpen] = useState(false)
  const [query, setQuery] = useState('')
  const searchable = options.length > SELECT_SEARCH_THRESHOLD
  const shown = useMemo(() => {
    const filtered = filterSelectOptions(options, query)
    return allowEmpty && !query.trim() ? [{ value: '', label: placeholder }, ...filtered] : filtered
  }, [options, query, allowEmpty, placeholder])
  const current = selectedOptionLabel(options, value)

  const close = () => {
    setOpen(false)
    setQuery('')
  }

  return (
    <View style={styles.wrap}>
      <Text style={styles.label}>{label}</Text>
      <Pressable
        testID={testID}
        accessibilityRole="button"
        accessibilityLabel={label}
        accessibilityValue={{ text: current ?? placeholder }}
        accessibilityState={{ expanded: open }}
        onPress={() => setOpen(true)}
        style={({ pressed }) => [styles.field, pressed && styles.fieldPressed]}
      >
        <Text style={[styles.value, !current && styles.placeholder]} numberOfLines={1}>
          {current ?? placeholder}
        </Text>
        <Text style={styles.chevron} accessibilityElementsHidden importantForAccessibility="no">
          ▾
        </Text>
      </Pressable>
      <Modal visible={open} transparent animationType="slide" onRequestClose={close}>
        <Pressable style={styles.backdrop} onPress={close} accessibilityRole="button" accessibilityLabel={t('common.close')} />
        <SafeAreaView edges={['bottom']} style={styles.sheet}>
          <View style={styles.sheetHeader}>
            <Text style={styles.sheetTitle}>{label}</Text>
            <Pressable onPress={close} accessibilityRole="button" hitSlop={8} style={styles.closeBtn}>
              <Text style={styles.closeText}>{t('common.close')}</Text>
            </Pressable>
          </View>
          {searchable ? (
            <TextInput
              value={query}
              onChangeText={setQuery}
              placeholder={t('common.search')}
              placeholderTextColor={colors.faint}
              autoCorrect={false}
              autoCapitalize="none"
              style={styles.search}
              accessibilityLabel={t('common.search')}
            />
          ) : null}
          <FlatList
            data={shown}
            keyExtractor={(item) => item.value || '__empty__'}
            keyboardShouldPersistTaps="handled"
            ListEmptyComponent={<Text style={styles.empty}>{t('common.noData')}</Text>}
            renderItem={({ item }) => {
              const selected = item.value === value
              return (
                <Pressable
                  accessibilityRole="button"
                  accessibilityState={{ selected }}
                  onPress={() => {
                    onChange(item.value)
                    close()
                  }}
                  style={({ pressed }) => [styles.option, pressed && styles.optionPressed]}
                >
                  <Text style={[styles.optionText, selected && styles.optionSelected, !item.value && styles.placeholder]}>
                    {item.label}
                  </Text>
                  {selected ? <Text style={styles.check}>✓</Text> : null}
                </Pressable>
              )
            }}
          />
        </SafeAreaView>
      </Modal>
    </View>
  )
}

const styles = StyleSheet.create({
  wrap: { gap: 6 },
  label: { fontSize: 13, fontWeight: '600', color: colors.muted },
  field: {
    minHeight: touch.min,
    borderWidth: 1,
    borderColor: colors.inputBorder,
    borderRadius: radius.input,
    paddingHorizontal: 12,
    backgroundColor: colors.surface,
    flexDirection: 'row',
    alignItems: 'center',
    gap: space.sm,
  },
  fieldPressed: { backgroundColor: colors.heroStart, borderColor: colors.purple },
  value: { flex: 1, fontSize: 16, color: colors.text },
  placeholder: { color: colors.faint },
  chevron: { fontSize: 14, color: colors.muted },
  backdrop: { flex: 1, backgroundColor: '#11182766' },
  sheet: {
    maxHeight: '75%',
    backgroundColor: colors.surface,
    borderTopLeftRadius: radius.card,
    borderTopRightRadius: radius.card,
    paddingHorizontal: space.md,
    paddingTop: space.sm,
  },
  sheetHeader: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', minHeight: touch.min },
  sheetTitle: { fontSize: 16, fontWeight: '700', color: colors.text },
  closeBtn: { minHeight: touch.min, justifyContent: 'center' },
  closeText: { color: colors.purple, fontWeight: '600', fontSize: 15 },
  search: {
    minHeight: touch.min,
    borderWidth: 1,
    borderColor: colors.inputBorder,
    borderRadius: radius.input,
    paddingHorizontal: 12,
    color: colors.text,
    fontSize: 16,
    marginBottom: space.xs,
  },
  option: {
    minHeight: touch.min,
    paddingVertical: 12,
    flexDirection: 'row',
    alignItems: 'center',
    borderBottomWidth: StyleSheet.hairlineWidth,
    borderBottomColor: colors.inputBorder,
  },
  optionPressed: { backgroundColor: colors.heroStart },
  optionText: { flex: 1, fontSize: 16, color: colors.text },
  optionSelected: { color: colors.purple, fontWeight: '700' },
  check: { color: colors.purple, fontSize: 16, fontWeight: '700' },
  empty: { color: colors.muted, paddingVertical: space.md, textAlign: 'center' },
})
