import fs from 'fs'
import path from 'path'

type StorekitProduct = {
  productID: string
  displayPrice: string
  type: string
  referenceName: string
}

const EXPECTED_PRODUCTS = [
  { productID: 'credits_005', displayPrice: '5.89', referenceName: '5 Credits' },
  { productID: 'credits_010', displayPrice: '11.90', referenceName: '10 Credits' },
  { productID: 'credits_030', displayPrice: '35.49', referenceName: '30 Credits' },
  { productID: 'credits_050', displayPrice: '58.90', referenceName: '50 Credits' },
  { productID: 'credits_100', displayPrice: '117.99', referenceName: '100 Credits' },
  { productID: 'credits_150', displayPrice: '176.99', referenceName: '150 Credits' },
] as const

function readStorekitProducts(): StorekitProduct[] {
  const filePath = path.join(__dirname, '../../../storekit/GlobalAuditionCredits.storekit')
  const parsed = JSON.parse(fs.readFileSync(filePath, 'utf8')) as { products?: StorekitProduct[] }
  return parsed.products ?? []
}

describe('App Review StoreKit configuration', () => {
  it('lists the six consumable credit SKUs with the App Store USD prices', () => {
    const products = readStorekitProducts()
    expect(products).toHaveLength(EXPECTED_PRODUCTS.length)
    for (const expected of EXPECTED_PRODUCTS) {
      const match = products.find((item) => item.productID === expected.productID)
      expect(match).toMatchObject({
        productID: expected.productID,
        displayPrice: expected.displayPrice,
        referenceName: expected.referenceName,
        type: 'Consumable',
      })
    }
  })
})
