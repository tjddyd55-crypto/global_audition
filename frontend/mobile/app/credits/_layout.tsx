import { Slot } from 'expo-router'
import { AppErrorBoundary } from '../../src/components/AppErrorBoundary'

export default function CreditsLayout() {
  return (
    <AppErrorBoundary>
      <Slot />
    </AppErrorBoundary>
  )
}
