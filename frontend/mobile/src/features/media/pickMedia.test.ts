import { pickLibraryImage, pickLibraryVideo } from './pickMedia'

const launchImageLibraryAsync = jest.fn()
const requestMediaLibraryPermissionsAsync = jest.fn()

jest.mock('expo-image-picker', () => ({
  launchImageLibraryAsync: (...args: unknown[]) => launchImageLibraryAsync(...args),
  requestMediaLibraryPermissionsAsync: (...args: unknown[]) =>
    requestMediaLibraryPermissionsAsync(...args),
}))

describe('pickMedia', () => {
  beforeEach(() => {
    launchImageLibraryAsync.mockReset()
    requestMediaLibraryPermissionsAsync.mockReset()
  })

  it('opens the system library picker for a video without requesting media-library permission', async () => {
    launchImageLibraryAsync.mockResolvedValue({
      canceled: false,
      assets: [{ uri: 'file:///tmp/clip.mp4', mimeType: 'video/mp4', fileName: 'clip.mp4', fileSize: 12 }],
    })
    await expect(pickLibraryVideo()).resolves.toEqual({
      uri: 'file:///tmp/clip.mp4',
      mimeType: 'video/mp4',
      fileName: 'clip.mp4',
      fileSize: 12,
    })
    expect(requestMediaLibraryPermissionsAsync).not.toHaveBeenCalled()
    expect(launchImageLibraryAsync).toHaveBeenCalledWith({
      mediaTypes: ['videos'],
      allowsEditing: false,
      quality: 1,
    })
  })

  it('opens the system library picker for an image without requesting media-library permission', async () => {
    launchImageLibraryAsync.mockResolvedValue({
      canceled: false,
      assets: [{ uri: 'file:///tmp/photo.jpg', mimeType: 'image/jpeg', fileName: 'photo.jpg', fileSize: 4 }],
    })
    await expect(pickLibraryImage()).resolves.toEqual({
      uri: 'file:///tmp/photo.jpg',
      mimeType: 'image/jpeg',
      fileName: 'photo.jpg',
      fileSize: 4,
    })
    expect(requestMediaLibraryPermissionsAsync).not.toHaveBeenCalled()
    expect(launchImageLibraryAsync).toHaveBeenCalledWith({
      mediaTypes: ['images'],
      allowsEditing: true,
      quality: 0.8,
    })
  })

  it('returns null when the user cancels the picker', async () => {
    launchImageLibraryAsync.mockResolvedValue({ canceled: true, assets: [] })
    await expect(pickLibraryVideo()).resolves.toBeNull()
    await expect(pickLibraryImage()).resolves.toBeNull()
    expect(requestMediaLibraryPermissionsAsync).not.toHaveBeenCalled()
  })
})
