export type StoreSkuPrice = {
  id?: string
  displayPrice?: string | null
}

export function displayPriceForSku(products: StoreSkuPrice[], sku: string): string | null {
  const match = products.find((item) => item.id === sku)
  const price = match?.displayPrice?.trim()
  return price ? price : null
}

/** Native purchase stays blocked until the store SDK returns the price that will be charged. */
export function storePurchaseBlocked(input: {
  nativeAvailable: boolean
  ready: boolean
  lookupError: string | null
  price: string | null
}): boolean {
  if (!input.nativeAvailable || input.lookupError) return true
  return !input.ready || !input.price
}
