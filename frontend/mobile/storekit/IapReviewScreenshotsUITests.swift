import StoreKitTest
import XCTest

/// App Review용 크레딧 상품 화면을 실제 시뮬레이터에서 캡처한다.
/// 가격은 StoreKit Testing(.storekit)이 내려준 값만 사용한다.
final class IapReviewScreenshotsUITests: XCTestCase {
  private var storeKitSession: SKTestSession?
  private let products: [ReviewProduct] = [
    ReviewProduct(sku: "credits_005", displayPrice: "$5.89"),
    ReviewProduct(sku: "credits_010", displayPrice: "$11.90"),
    ReviewProduct(sku: "credits_030", displayPrice: "$35.49"),
    ReviewProduct(sku: "credits_050", displayPrice: "$58.90"),
    ReviewProduct(sku: "credits_100", displayPrice: "$117.99"),
    ReviewProduct(sku: "credits_150", displayPrice: "$176.99"),
  ]

  override func setUpWithError() throws {
    continueAfterFailure = false
    let session = try SKTestSession(configurationFileNamed: "GlobalAuditionCredits")
    session.resetToDefaultState()
    session.clearTransactions()
    session.disableDialogs = true
    storeKitSession = session
  }

  func testCaptureConsumableCheckoutScreenshots() throws {
    let app = XCUIApplication()
    app.launch()
    dismissOptionalPrompts(in: app)
    signInFromProfileIfNeeded(in: app)
    openCreditsStore(in: app)
    waitForStorePrices(in: app)

    for product in products {
      captureCheckout(for: product, in: app)
    }
  }

  private func captureCheckout(for product: ReviewProduct, in app: XCUIApplication) {
    openCheckout(for: product, in: app)
    XCTAssertTrue(
      app.staticTexts[product.displayPrice].waitForExistence(timeout: 20)
        || app.staticTexts.containing(NSPredicate(format: "label CONTAINS %@", product.displayPrice)).firstMatch.exists,
      "StoreKit price \(product.displayPrice) was not visible for \(product.sku)"
    )
    XCTAssertTrue(
      app.staticTexts.containing(NSPredicate(format: "label CONTAINS %@", product.sku)).firstMatch.waitForExistence(timeout: 10),
      "Store product id \(product.sku) was not visible on checkout"
    )
    attachScreenshot(named: "\(product.sku).png")
    tapBackToPacks(in: app)
    waitForStorePrices(in: app)
  }

  private func signInFromProfileIfNeeded(in app: XCUIApplication) {
    XCTAssertTrue(app.tabBars.buttons["Profile"].waitForExistence(timeout: 20), "Profile tab was not shown")
    app.tabBars.buttons["Profile"].tap()
    if app.buttons["Credits"].waitForExistence(timeout: 6) {
      return
    }
    openLogin(in: app)
    submitReviewerCredentials(in: app)
    XCTAssertTrue(app.tabBars.buttons["Profile"].waitForExistence(timeout: 30), "Login did not return to the main tabs")
    app.tabBars.buttons["Profile"].tap()
    XCTAssertTrue(app.buttons["Credits"].waitForExistence(timeout: 20), "Login did not reach the signed-in profile")
  }

  private func openLogin(in app: XCUIApplication) {
    if app.textFields["Email"].waitForExistence(timeout: 3) {
      return
    }
    let login = app.buttons["Login"]
    XCTAssertTrue(login.waitForExistence(timeout: 10), "Login button was not shown")
    login.tap()
    XCTAssertTrue(app.textFields["Email"].waitForExistence(timeout: 15), "Login form was not shown")
  }

  private func submitReviewerCredentials(in app: XCUIApplication) {
    fillField(app.textFields["Email"], value: requiredSecret("GA_REVIEWER_EMAIL"))
    fillSecureField(app.secureTextFields["Password"], value: requiredSecret("GA_REVIEWER_PASSWORD"))
    app.buttons["Login"].tap()
    dismissSavePasswordIfNeeded(in: app)
  }

  private func openCreditsStore(in app: XCUIApplication) {
    if !app.buttons["Credits"].exists {
      app.tabBars.buttons["Profile"].tap()
    }
    let credits = app.buttons["Credits"]
    scrollUntilHittable(credits, in: app)
    credits.tap()
    XCTAssertTrue(app.staticTexts["Credit packs"].waitForExistence(timeout: 25), "Credits store did not open")
  }

  private func waitForStorePrices(in app: XCUIApplication) {
    let blocked = app.staticTexts["This product cannot be bought because the store price could not be loaded."]
    let firstPrice = app.staticTexts.containing(NSPredicate(format: "label CONTAINS %@", products[0].displayPrice)).firstMatch
    XCTAssertTrue(firstPrice.waitForExistence(timeout: 40), "StoreKit prices did not load on the credits screen")
    XCTAssertFalse(blocked.exists, "Credits screen showed the missing store price message")
  }

  private func openCheckout(for product: ReviewProduct, in app: XCUIApplication) {
    let priceLabel = app.staticTexts.containing(NSPredicate(format: "label CONTAINS %@", product.displayPrice)).firstMatch
    scrollUntilHittable(priceLabel, in: app)
    tapBuyCredits(near: priceLabel, in: app)
    XCTAssertTrue(app.staticTexts["Credit checkout"].waitForExistence(timeout: 20), "Checkout did not open for \(product.sku)")
  }

  private func tapBuyCredits(near priceLabel: XCUIElement, in app: XCUIApplication) {
    let buttons = app.buttons.matching(NSPredicate(format: "label == %@", "Buy credits"))
    var chosen: XCUIElement?
    var bestDelta = CGFloat.greatestFiniteMagnitude
    for index in 0..<buttons.count {
      let button = buttons.element(boundBy: index)
      guard button.exists, button.isHittable else { continue }
      let delta = button.frame.minY - priceLabel.frame.maxY
      if delta >= -12, delta < bestDelta {
        chosen = button
        bestDelta = delta
      }
    }
    guard let chosen else {
      XCTFail("Buy credits button was not found next to \(priceLabel.label)")
      return
    }
    chosen.tap()
  }

  private func tapBackToPacks(in app: XCUIApplication) {
    let back = app.buttons["Back to packs"]
    XCTAssertTrue(back.waitForExistence(timeout: 10), "Back to packs was missing")
    back.tap()
    XCTAssertTrue(app.staticTexts["Credit packs"].waitForExistence(timeout: 15), "Did not return to credit packs")
  }

  private func attachScreenshot(named name: String) {
    let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
    attachment.name = name
    attachment.lifetime = .keepAlways
    add(attachment)
  }

  private func fillField(_ field: XCUIElement, value: String) {
    XCTAssertTrue(field.waitForExistence(timeout: 10), "Expected text field was missing")
    field.tap()
    field.typeText(value)
  }

  private func fillSecureField(_ field: XCUIElement, value: String) {
    XCTAssertTrue(field.waitForExistence(timeout: 10), "Expected password field was missing")
    field.tap()
    field.typeText(value)
  }

  private func dismissOptionalPrompts(in app: XCUIApplication) {
    let later = app.buttons["Later"]
    if later.waitForExistence(timeout: 4) {
      later.tap()
    }
  }

  private func dismissSavePasswordIfNeeded(in app: XCUIApplication) {
    let notNow = app.buttons["Not Now"]
    if notNow.waitForExistence(timeout: 3) {
      notNow.tap()
    }
  }

  private func scrollUntilHittable(_ element: XCUIElement, in app: XCUIApplication) {
    for _ in 0..<8 {
      if element.exists, element.isHittable {
        return
      }
      app.swipeUp()
    }
    XCTAssertTrue(element.waitForExistence(timeout: 5), "Could not scroll the target element into view")
  }

  private func requiredSecret(_ name: String) -> String {
    let value = ProcessInfo.processInfo.environment[name]?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
    XCTAssertFalse(value.isEmpty, "Missing required UI test secret \(name)")
    return value
  }
}

private struct ReviewProduct {
  let sku: String
  let displayPrice: String
}
