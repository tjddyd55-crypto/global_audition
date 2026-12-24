import StoreKitTest
import UIKit
import XCTest

/// App Review용 크레딧 상품 화면을 실제 시뮬레이터에서 캡처한다.
/// 가격은 StoreKit Testing(.storekit)이 내려준 값만 사용한다.
final class IapReviewScreenshotsUITests: XCTestCase {
  private static let focusDelay: TimeInterval = 0.5
  private static let keystrokeDelay: TimeInterval = 0.05
  private var storeKitSession: SKTestSession?
  private var app: XCUIApplication?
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

  override func tearDown() {
    if let testRun, !testRun.hasSucceeded {
      saveFailureDiagnostics()
    }
    super.tearDown()
  }

  func testCaptureConsumableCheckoutScreenshots() throws {
    let launched = XCUIApplication()
    launched.launchArguments += ["-AppleLanguages", "(en)", "-AppleLocale", "en_US"]
    launched.launch()
    app = launched
    XCTAssertTrue(launched.wait(for: .runningForeground, timeout: 30), "App did not become active")
    assertJavaScriptBundleLoaded(in: launched)
    dismissOptionalPrompts(in: launched)
    signInFromProfileIfNeeded(in: launched)
    openCreditsStore(in: launched)
    waitForStorePrices(in: launched)

    for product in products {
      captureCheckout(for: product, in: launched)
    }
  }

  private func captureCheckout(for product: ReviewProduct, in app: XCUIApplication) {
    openCheckout(for: product, in: app)
    let checkout = app.descendants(matching: .any)["credits-checkout"]
    XCTAssertTrue(checkout.waitForExistence(timeout: 20), "Checkout screen was not shown for \(product.sku)")
    XCTAssertTrue(
      elementContaining(product.displayPrice, in: app).waitForExistence(timeout: 20),
      "StoreKit price \(product.displayPrice) was not visible for \(product.sku)"
    )
    XCTAssertTrue(
      elementContaining(product.sku, in: app).waitForExistence(timeout: 10),
      "Store product id \(product.sku) was not visible on checkout"
    )
    attachScreenshot(named: "\(product.sku).png")
    tapBackToPacks(in: app)
    waitForStorePrices(in: app)
  }

  private func signInFromProfileIfNeeded(in app: XCUIApplication) {
    guard waitForProfileTab(in: app, timeout: 60) else {
      XCTFail("Profile tab was not shown")
      return
    }
    profileTab(in: app).tap()
    waitForSettledProfile(in: app)
    if creditsEntry(in: app).exists {
      return
    }
    openLogin(in: app)
    assertReviewerCredentialsAcceptedByApi()
    submitReviewerCredentials(in: app)
    if app.staticTexts["Invalid email or password"].waitForExistence(timeout: 3) {
      XCTFail("Reviewer login was rejected")
      return
    }
    XCTAssertTrue(waitForProfileTab(in: app, timeout: 30), "Login did not return to the main tabs")
    profileTab(in: app).tap()
    XCTAssertTrue(creditsEntry(in: app).waitForExistence(timeout: 20), "Login did not reach the signed-in profile")
  }

  private func profileTab(in app: XCUIApplication) -> XCUIElement {
    let byId = app.descendants(matching: .any)["tab-profile"]
    if byId.exists {
      return byId
    }
    for label in ["Profile", "프로필"] {
      let predicate = NSPredicate(format: "label BEGINSWITH %@ OR identifier == %@", label, "tab-profile")
      let tabButton = app.tabBars.buttons.matching(predicate).firstMatch
      if tabButton.exists {
        return tabButton
      }
      let button = app.buttons.matching(predicate).firstMatch
      if button.exists {
        return button
      }
    }
    return byId
  }

  private func waitForProfileTab(in app: XCUIApplication, timeout: TimeInterval) -> Bool {
    let deadline = Date().addingTimeInterval(timeout)
    while Date() < deadline {
      if profileTab(in: app).exists {
        return true
      }
      RunLoop.current.run(until: Date().addingTimeInterval(0.5))
    }
    return profileTab(in: app).exists
  }

  private func waitForSettledProfile(in app: XCUIApplication) {
    let deadline = Date().addingTimeInterval(45)
    while Date() < deadline {
      if creditsEntry(in: app).exists || loginEntry(in: app).exists {
        return
      }
      RunLoop.current.run(until: Date().addingTimeInterval(0.5))
    }
    XCTFail("Profile did not finish loading the signed-in or guest actions")
  }

  private func loginEntry(in app: XCUIApplication) -> XCUIElement {
    firstExisting([
      app.descendants(matching: .any)["profile-login"],
      app.buttons["Login"],
      app.buttons["로그인"],
    ])
  }

  private func creditsEntry(in app: XCUIApplication) -> XCUIElement {
    let byId = app.descendants(matching: .any)["profile-credits"]
    if byId.exists {
      return byId
    }
    if app.buttons["Credits"].exists {
      return app.buttons["Credits"]
    }
    return app.buttons["크레딧"]
  }

  private func openLogin(in app: XCUIApplication) {
    if loginEmailField(in: app).waitForExistence(timeout: 3) {
      return
    }
    let login = firstExisting([
      app.descendants(matching: .any)["profile-login"],
      app.buttons["Login"],
      app.buttons["로그인"],
      app.buttons["Sign in"],
    ])
    XCTAssertTrue(login.waitForExistence(timeout: 10), "Login button was not shown")
    login.tap()
    XCTAssertTrue(loginEmailField(in: app).waitForExistence(timeout: 15), "Login form was not shown")
  }

  private func submitReviewerCredentials(in app: XCUIApplication) {
    let email = requiredSecret("GA_REVIEWER_EMAIL")
    let password = requiredSecret("GA_REVIEWER_PASSWORD")
    fillField(loginEmailField(in: app), value: email)
    XCTAssertTrue((loginEmailField(in: app).value as? String) == email, "Email field did not keep the reviewer email")
    fillSecureField(loginPasswordField(in: app), value: password)
    if (loginEmailField(in: app).value as? String) != email {
      fillField(loginEmailField(in: app), value: email)
      fillSecureField(loginPasswordField(in: app), value: password)
    }
    XCTAssertTrue((loginEmailField(in: app).value as? String) == email, "Email field changed before login submit")
    XCTAssertTrue(passwordFieldMatchesLength(loginPasswordField(in: app), expected: password.count), "Password field length did not match")
    dismissKeyboard(in: app)
    // React Native controlled inputs need a beat after paste before submit reads state.
    RunLoop.current.run(until: Date().addingTimeInterval(Self.focusDelay))
    XCTAssertTrue((loginEmailField(in: app).value as? String) == email, "Email field changed after the keyboard closed")
    firstExisting([
      app.descendants(matching: .any)["login-submit"],
      app.buttons["Login"],
      app.buttons["로그인"],
    ]).tap()
    dismissSavePasswordIfNeeded(in: app)
  }

  private func loginEmailField(in app: XCUIApplication) -> XCUIElement {
    firstExisting([
      app.descendants(matching: .any)["login-email"],
      app.textFields["Email"],
      app.textFields["이메일"],
    ])
  }

  private func loginPasswordField(in app: XCUIApplication) -> XCUIElement {
    firstExisting([
      app.descendants(matching: .any)["login-password"],
      app.secureTextFields["Password"],
      app.secureTextFields["비밀번호"],
    ])
  }

  private func openCreditsStore(in app: XCUIApplication) {
    if !creditsEntry(in: app).exists {
      profileTab(in: app).tap()
    }
    let credits = creditsEntry(in: app)
    scrollUntilHittable(credits, in: app)
    credits.tap()
    let store = app.descendants(matching: .any)["credits-store"]
    XCTAssertTrue(
      store.waitForExistence(timeout: 45) || app.staticTexts["Credits"].waitForExistence(timeout: 5),
      "Credits store did not open"
    )
  }

  private func waitForStorePrices(in app: XCUIApplication) {
    let blocked = elementContaining("store price could not be loaded", in: app)
    let firstBuy = app.descendants(matching: .any)["credits-buy-\(products[0].sku)"]
    let firstPrice = elementContaining(products[0].displayPrice, in: app)
    XCTAssertTrue(
      firstBuy.waitForExistence(timeout: 40) || firstPrice.waitForExistence(timeout: 5),
      "StoreKit prices did not load on the credits screen"
    )
    XCTAssertFalse(blocked.exists, "Credits screen showed the missing store price message")
  }

  private func openCheckout(for product: ReviewProduct, in app: XCUIApplication) {
    let buy = app.descendants(matching: .any)["credits-buy-\(product.sku)"]
    if buy.waitForExistence(timeout: 8) {
      scrollUntilHittable(buy, in: app)
      buy.tap()
    } else {
      let priceLabel = elementContaining(product.displayPrice, in: app)
      scrollUntilHittable(priceLabel, in: app)
      tapBuyCredits(near: priceLabel, in: app)
    }
    XCTAssertTrue(
      app.descendants(matching: .any)["credits-checkout"].waitForExistence(timeout: 20)
        || app.staticTexts["Credit checkout"].waitForExistence(timeout: 5),
      "Checkout did not open for \(product.sku)"
    )
  }

  private func tapBuyCredits(near priceLabel: XCUIElement, in app: XCUIApplication) {
    let buttons = app.buttons.matching(NSPredicate(format: "label == %@ OR label == %@", "Buy credits", "충전하기"))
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
    let back = firstExisting([
      app.descendants(matching: .any)["credits-checkout-back"],
      app.buttons["Back to packs"],
      app.buttons["상품으로"],
    ])
    XCTAssertTrue(back.waitForExistence(timeout: 10), "Back to packs was missing")
    back.tap()
    XCTAssertTrue(
      app.descendants(matching: .any)["credits-store"].waitForExistence(timeout: 15)
        || app.staticTexts["Credits"].waitForExistence(timeout: 5),
      "Did not return to credit packs"
    )
  }

  private func attachScreenshot(named name: String) {
    let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
    attachment.name = name
    attachment.lifetime = .keepAlways
    add(attachment)
  }

  private func saveFailureDiagnostics() {
    let launched = app ?? XCUIApplication()
    clearCredentialFields(in: launched)
    let description = redacted(launched.debugDescription)
    print("UI test failure hierarchy:\n\(description)")
    let screenshot = XCUIScreen.main.screenshot()
    let attachment = XCTAttachment(screenshot: screenshot)
    attachment.name = "failure-diagnostics.png"
    attachment.lifetime = .keepAlways
    add(attachment)
    writeDiagnostics(description: description, screenshot: screenshot.pngRepresentation)
  }

  private func writeDiagnostics(description: String, screenshot: Data) {
    let directory = ProcessInfo.processInfo.environment["IAP_DIAGNOSTICS_DIR"] ?? NSTemporaryDirectory()
    let folder = URL(fileURLWithPath: directory, isDirectory: true)
    try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
    try? description.data(using: .utf8)?.write(to: folder.appendingPathComponent("ui-hierarchy.txt"))
    try? screenshot.write(to: folder.appendingPathComponent("failure-diagnostics.png"))
  }

  private func redacted(_ text: String) -> String {
    var result = text
    for key in ["GA_REVIEWER_EMAIL", "GA_REVIEWER_PASSWORD"] {
      guard let value = ProcessInfo.processInfo.environment[key], !value.isEmpty else { continue }
      result = result.replacingOccurrences(of: value, with: "[redacted]")
    }
    return result
  }

  private func fillField(_ field: XCUIElement, value: String) {
    XCTAssertTrue(field.waitForExistence(timeout: 10), "Expected text field was missing")
    pasteOrType(into: field, value: value)
    if (field.value as? String) != value {
      selectAllAndDelete(field)
      typeLosslessly(into: field, value: value)
    }
    XCTAssertTrue((field.value as? String) == value, "Text field did not keep the typed value")
  }

  private func fillSecureField(_ field: XCUIElement, value: String) {
    XCTAssertTrue(field.waitForExistence(timeout: 10), "Expected password field was missing")
    pasteOrType(into: field, value: value)
    if !passwordFieldMatchesLength(field, expected: value.count) {
      selectAllAndDelete(field)
      typeLosslessly(into: field, value: value)
    }
    XCTAssertTrue(passwordFieldMatchesLength(field, expected: value.count), "Password field length did not match")
  }

  private func pasteOrType(into field: XCUIElement, value: String) {
    clearField(field)
    focusField(field)
    UIPasteboard.general.string = value
    field.press(forDuration: 1.0)
    let paste = XCUIApplication().menuItems["Paste"]
    if paste.waitForExistence(timeout: 2) {
      paste.tap()
      allowPasteIfNeeded()
      RunLoop.current.run(until: Date().addingTimeInterval(Self.focusDelay))
    }
    UIPasteboard.general.string = ""
    if fieldHasExpectedContent(field, value: value) {
      return
    }
    typeLosslessly(into: field, value: value)
  }

  private func allowPasteIfNeeded() {
    let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
    let allow = springboard.buttons["Allow Paste"]
    if allow.waitForExistence(timeout: 2) {
      allow.tap()
    }
  }

  private func fieldHasExpectedContent(_ field: XCUIElement, value: String) -> Bool {
    if field.elementType == .secureTextField {
      return passwordFieldMatchesLength(field, expected: value.count)
    }
    return (field.value as? String) == value
  }

  private func typeLosslessly(into field: XCUIElement, value: String) {
    clearField(field)
    focusField(field)
    for character in value {
      field.typeText(String(character))
      RunLoop.current.run(until: Date().addingTimeInterval(Self.keystrokeDelay))
    }
  }

  private func focusField(_ field: XCUIElement) {
    field.tap()
    RunLoop.current.run(until: Date().addingTimeInterval(Self.focusDelay))
  }

  private func clearField(_ field: XCUIElement) {
    for _ in 0..<3 {
      focusField(field)
      guard let current = field.value as? String, !current.isEmpty else { return }
      if current == field.placeholderValue { return }
      field.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: current.count + 2))
    }
  }

  private func selectAllAndDelete(_ field: XCUIElement) {
    focusField(field)
    field.press(forDuration: 1.0)
    let selectAll = field.menuItems["Select All"].exists ? field.menuItems["Select All"] : XCUIApplication().menuItems["Select All"]
    if selectAll.waitForExistence(timeout: 2) {
      selectAll.tap()
    }
    field.typeText(XCUIKeyboardKey.delete.rawValue)
  }

  private func passwordFieldHasValue(_ field: XCUIElement) -> Bool {
    guard let current = field.value as? String else { return false }
    return !current.isEmpty && current != field.placeholderValue
  }

  private func passwordFieldMatchesLength(_ field: XCUIElement, expected: Int) -> Bool {
    guard passwordFieldHasValue(field), let current = field.value as? String else { return false }
    return current.count == expected
  }

  private func clearCredentialFields(in app: XCUIApplication) {
    let email = loginEmailField(in: app)
    if email.exists {
      clearField(email)
    }
    let password = loginPasswordField(in: app)
    if password.exists {
      clearField(password)
    }
  }

  private func dismissKeyboard(in app: XCUIApplication) {
    let navigationBar = app.navigationBars["Login"]
    if navigationBar.exists {
      navigationBar.tap()
      return
    }
    app.swipeDown()
  }

  private func assertJavaScriptBundleLoaded(in app: XCUIApplication) {
    let redbox = app.descendants(matching: .any)["redbox-error"]
    if redbox.waitForExistence(timeout: 3) {
      XCTFail("App showed a React Native error: \(redbox.label)")
    }
  }

  private func dismissOptionalPrompts(in app: XCUIApplication) {
    let later = firstExisting([app.buttons["Later"], app.buttons["나중에"]])
    if later.waitForExistence(timeout: 4) {
      later.tap()
    }
  }

  private func dismissSavePasswordIfNeeded(in app: XCUIApplication) {
    let notNow = firstExisting([app.buttons["Not Now"], app.buttons["나중에"]])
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

  private func elementContaining(_ text: String, in app: XCUIApplication) -> XCUIElement {
    app.descendants(matching: .any).containing(NSPredicate(format: "label CONTAINS %@", text)).firstMatch
  }

  private func firstExisting(_ elements: [XCUIElement]) -> XCUIElement {
    elements.first(where: \.exists) ?? elements[0]
  }

  private func assertReviewerCredentialsAcceptedByApi() {
    let email = requiredSecret("GA_REVIEWER_EMAIL")
    let password = requiredSecret("GA_REVIEWER_PASSWORD")
    guard let url = URL(string: "https://frontend-production-8613a.up.railway.app/api/auth/login") else {
      XCTFail("Login API URL was invalid")
      return
    }
    var request = URLRequest(url: url)
    request.httpMethod = "POST"
    request.setValue("application/json", forHTTPHeaderField: "Content-Type")
    request.httpBody = try? JSONSerialization.data(withJSONObject: ["email": email, "password": password])
    let finished = expectation(description: "reviewer login api")
    var status = 0
    URLSession.shared.dataTask(with: request) { _, response, _ in
      status = (response as? HTTPURLResponse)?.statusCode ?? 0
      finished.fulfill()
    }.resume()
    wait(for: [finished], timeout: 20)
    XCTAssertTrue((200..<300).contains(status), "Reviewer credentials were rejected by the API")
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
