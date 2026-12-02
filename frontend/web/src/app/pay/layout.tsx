import type { Metadata } from 'next'
import type { ReactNode } from 'react'

export const metadata: Metadata = {
  title: 'GLOBAL AUDITION — Secure payment',
  robots: { index: false, follow: false },
  referrer: 'no-referrer',
}

export default function CustomerPayLayout({ children }: { children: ReactNode }) {
  return (
    <div className="min-h-screen bg-gray-50 text-gray-900" data-testid="customer-pay-shell">
      {children}
    </div>
  )
}