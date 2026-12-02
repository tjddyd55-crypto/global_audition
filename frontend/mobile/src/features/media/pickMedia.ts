import * as ImagePicker from 'expo-image-picker'

export type PickedMedia = {
  uri: string
  mimeType?: string
  fileName?: string
  fileSize?: number
}

/**
 * 네이티브 피커만 담당한다. 지원 제출은 백엔드가 URL만 받으므로
 * 선택한 파일은 업로드하지 않고 UX 보조로만 쓴다.
 *
 * Android 13+ 시스템 Photo Picker(expo-image-picker 기본값)는
 * READ_MEDIA_* / READ_EXTERNAL_STORAGE 없이 사용자가 고른 파일만 전달한다.
 * 광역 미디어 권한을 요청하지 않는다.
 */
async function openLibrary(options: ImagePicker.ImagePickerOptions): Promise<PickedMedia | null> {
  const result = await ImagePicker.launchImageLibraryAsync(options)
  if (result.canceled || !result.assets[0]) return null
  const asset = result.assets[0]
  return {
    uri: asset.uri,
    mimeType: asset.mimeType,
    fileName: asset.fileName ?? undefined,
    fileSize: asset.fileSize,
  }
}

export async function pickLibraryVideo(): Promise<PickedMedia | null> {
  return openLibrary({
    mediaTypes: ['videos'],
    allowsEditing: false,
    quality: 1,
  })
}

export async function pickLibraryImage(): Promise<PickedMedia | null> {
  return openLibrary({
    mediaTypes: ['images'],
    allowsEditing: true,
    quality: 0.8,
  })
}
