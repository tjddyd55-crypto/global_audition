import { Image } from 'react-native'

const ICON_SIZE_PX = 20

const GOOGLE_G = require('../../../assets/brand/google-g.png')
const APPLE_LOGO = require('../../../assets/brand/apple-logo.png')
const FACEBOOK_F = require('../../../assets/brand/facebook-f.png')

type IconProps = {
  size?: number
}

/** Google 공식 4색 G 마크. 장식용이므로 스크린리더에서 숨긴다. */
export function GoogleGIcon({ size = ICON_SIZE_PX }: IconProps) {
  return <BrandMark source={GOOGLE_G} size={size} />
}

/** Apple 공식 로고 실루엣. 버튼 배경이 검정이므로 흰색 PNG를 쓴다. */
export function AppleLogoIcon({ size = ICON_SIZE_PX }: IconProps) {
  return <BrandMark source={APPLE_LOGO} size={size} />
}

/** Facebook 공식 f 마크. 버튼 배경이 브랜드 블루이므로 흰색 PNG를 쓴다. */
export function FacebookFIcon({ size = ICON_SIZE_PX }: IconProps) {
  return <BrandMark source={FACEBOOK_F} size={size} />
}

function BrandMark({ source, size }: { source: number; size: number }) {
  return (
    <Image
      source={source}
      style={{ width: size, height: size }}
      resizeMode="contain"
      accessibilityElementsHidden
      importantForAccessibility="no"
    />
  )
}
