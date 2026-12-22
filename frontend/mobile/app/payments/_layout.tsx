import { Slot } from 'expo-router'
import { AppErrorBoundary } from '../../src/components/AppErrorBoundary'

export default function PaymentsLayout() {
  return (
    <AppErrorBoundary>
      <Slot />
    </AppErrorBoundary>
  )
}
