import { Tabs } from 'expo-router'
import { useTranslation } from 'react-i18next'
import { useSafeAreaInsets } from 'react-native-safe-area-context'
import { LanguageMenu } from '../../src/i18n/LanguageMenu'
import { colors } from '../../src/theme/tokens'
import { TabIcon, TabLabel } from '../../src/ui/tabs/TabChrome'
import {
  NATIVE_TAB_ITEMS,
  tabAccessibleLabelKey,
  tabVisibleLabelKey,
  type NativeTabRoute,
} from '../../src/ui/tabs/nativeTabItems'

/**
 * 아이콘 슬롯과 라벨 슬롯을 분리한다.
 * 보이는 이름은 하나이고, 스크린 리더는 전체 번역을 읽는다.
 */
/** 홈은 앱 이름, 나머지 탭은 그 탭 이름을 상단 헤더 제목으로 쓴다(화면 안에 같은 제목을 다시 그리지 않는다). */
export const HOME_HEADER_TITLE = 'GLOBAL AUDITION'

function tabOptions(route: NativeTabRoute, visible: string, accessible: string) {
  const { icon } = NATIVE_TAB_ITEMS[route]
  return {
    title: accessible,
    headerTitle: route === 'index' ? HOME_HEADER_TITLE : visible,
    tabBarAccessibilityLabel: accessible,
    tabBarButtonTestID: route === 'index' ? 'tab-home' : `tab-${route}`,
    tabBarIcon: ({ color }: { color: string }) => <TabIcon icon={icon} color={color} />,
    tabBarLabel: ({ color }: { color: string }) => <TabLabel label={visible} color={color} />,
  }
}

export default function TabsLayout() {
  const { t } = useTranslation()
  const insets = useSafeAreaInsets()
  return (
    <Tabs
      screenOptions={{
        headerShown: true,
        headerTitleAlign: 'left',
        headerTitleStyle: { fontWeight: '800', fontSize: 17, color: colors.text },
        headerRight: () => <LanguageMenu compact />,
        headerShadowVisible: false,
        tabBarActiveTintColor: colors.purple,
        tabBarInactiveTintColor: colors.faint,
        tabBarStyle: { height: 62 + insets.bottom, paddingTop: 6, paddingBottom: Math.max(insets.bottom, 8) },
        tabBarItemStyle: { flex: 1, flexBasis: 0, alignItems: 'center', justifyContent: 'center', paddingHorizontal: 0 },
        tabBarLabelStyle: { textAlign: 'center', alignSelf: 'center' },
        tabBarAllowFontScaling: false,
        tabBarLabelPosition: 'below-icon',
      }}
    >
      <Tabs.Screen name="index" options={tabOptions('index', t(tabVisibleLabelKey('index')), t(tabAccessibleLabelKey('index')))} />
      <Tabs.Screen name="auditions" options={tabOptions('auditions', t(tabVisibleLabelKey('auditions')), t(tabAccessibleLabelKey('auditions')))} />
      <Tabs.Screen name="channels" options={tabOptions('channels', t(tabVisibleLabelKey('channels')), t(tabAccessibleLabelKey('channels')))} />
      <Tabs.Screen name="vote" options={tabOptions('vote', t(tabVisibleLabelKey('vote')), t(tabAccessibleLabelKey('vote')))} />
      <Tabs.Screen name="applications" options={{ href: null, title: t('myApplications.title'), headerTitle: t('myApplications.title') }} />
      <Tabs.Screen name="profile" options={tabOptions('profile', t(tabVisibleLabelKey('profile')), t(tabAccessibleLabelKey('profile')))} />
    </Tabs>
  )
}
