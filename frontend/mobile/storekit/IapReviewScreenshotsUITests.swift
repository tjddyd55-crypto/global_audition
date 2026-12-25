import StoreKitTest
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
    if loginFailureVisible(in: app) {
      let email = requiredSecret("GA_REVIEWER_EMAIL")
      let password = requiredSecret("GA_REVIEWER_PASSWORD")
      let emailStillMatches = (loginEmailField(in: app).value as? String) == email
      let passwordLengthMatches = passwordFieldMatchesLength(loginPasswordField(in: app), expected: password.count)
      let diagnostic = loginFailureDiagnostic(in: app)
      XCTFail("Reviewer login failed \(diagnostic) emailMatch=\(emailStillMatches) passwordLengthMatch=\(passwordLengthMatches)")
      return
    }
    XCTAssertTrue(waitForLoginToClose(in: app), "Login screen did not close")
    XCTAssertTrue(openSignedInProfile(in: app), signedInProfileFailure(in: app))
  }

  private func waitForLoginToClose(in app: XCUIApplication) -> Bool {
    let deadline = Date().addingTimeInterval(30)
    while Date() < deadline {
      if !loginEmailField(in: app).exists && profileTab(in: app).exists {
        return true
      }
      RunLoop.current.run(until: Date().addingTimeInterval(0.5))
    }
    return false
  }

  private func openSignedInProfile(in app: XCUIApplication) -> Bool {
    for _ in 0..<3 {
      profileTab(in: app).tap()
      if creditsEntry(in: app).waitForExistence(timeout: 8) {
        return true
      }
      if loginEntry(in: app).exists {
        return false
      }
    }
    return creditsEntry(in: app).exists
  }

  private func signedInProfileFailure(in app: XCUIApplication) -> String {
    if loginEntry(in: app).exists {
      return "Login finished but the profile stayed signed out"
    }
    if app.descendants(matching: .any)["tab-home"].exists && !creditsEntry(in: app).exists {
      return "Login finished but the signed-in profile did not open"
    }
    return "Login did not reach the signed-in profile"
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
    enterReviewerCredentials(email: email, password: password, in: app)
    if !visibleCredentialsMatch(email: email, password: password, in: app) {
      enterReviewerCredentials(email: email, password: password, in: app)
    }
    XCTAssertTrue(
      (loginEmailField(in: app).value as? String) == email,
      "Email field changed after the keyboard closed"
    )
    XCTAssertTrue(
      passwordLengthSurvivedBlur(expected: password.count, in: app),
      "Password field changed after the keyboard closed"
    )
    XCTAssertTrue(
      (loginEmailField(in: app).value as? String) == email,
      "Email field changed before login submit"
    )
    firstExisting([
      app.descendants(matching: .any)["login-submit"],
      app.buttons["Login"],
      app.buttons["로그인"],
    ]).tap()
    dismissSavePasswordIfNeeded(in: app)
  }

  private func enterReviewerCredentials(email: String, password: String, in app: XCUIApplication) {
    fillField(loginEmailField(in: app), value: email, in: app)
    fillSecureField(loginPasswordField(in: app), value: password, in: app)
    dismissKeyboard(in: app)
    settleInput()
    // 포커스가 빠진 뒤 제어 입력값이 다시 그려질 시간을 준다.
    settleInput()
  }

  private func visibleCredentialsMatch(email: String, password: String, in app: XCUIApplication) -> Bool {
    (loginEmailField(in: app).value as? String) == email
      && passwordLengthSurvivedBlur(expected: password.count, in: app)
  }

  /// 보안 칸은 포커스가 없을 때 접근성 값이 비어 보일 수 있어, 그때만 다시 포커스해 길이를 확인한다.
  private func passwordLengthSurvivedBlur(expected: Int, in app: XCUIApplication) -> Bool {
    let field = loginPasswordField(in: app)
    if passwordFieldMatchesLength(field, expected: expected) {
      return true
    }
    focusField(field)
    let matched = passwordFieldMatchesLength(field, expected: expected)
    dismissKeyboard(in: app)
    settleInput()
    return matched
  }

  private func loginFailureVisible(in app: XCUIApplication) -> Bool {
    let diagnostic = app.descendants(matching: .any)["login-failure-diagnostic"]
    if diagnostic.waitForExistence(timeout: 8) {
      return true
    }
    return app.staticTexts["Invalid email or password"].exists
      || app.staticTexts["Could not reach the server"].exists
      || app.staticTexts["The request failed."].exists
      || app.staticTexts["The login response was invalid. Please try again."].exists
      || app.staticTexts["Could not save the session. Please try again."].exists
  }

  private func loginFailureDiagnostic(in app: XCUIApplication) -> String {
    let diagnostic = app.descendants(matching: .any)["login-failure-diagnostic"]
    guard diagnostic.exists else { return "kind=missing" }
    return diagnostic.label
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

  private func fillField(_ field: XCUIElement, value: String, in app: XCUIApplication) {
    XCTAssertTrue(field.waitForExistence(timeout: 10), "Expected text field was missing")
    typeOnSoftwareKeyboard(value, into: field, in: app)
    if (field.value as? String) != value {
      typeOnSoftwareKeyboard(value, into: field, in: app)
    }
    XCTAssertTrue((field.value as? String) == value, "Text field did not keep the typed value")
  }

  private func fillSecureField(_ field: XCUIElement, value: String, in app: XCUIApplication) {
    XCTAssertTrue(field.waitForExistence(timeout: 10), "Expected password field was missing")
    typeOnSoftwareKeyboard(value, into: field, in: app)
    if !passwordFieldMatchesLength(field, expected: value.count) {
      typeOnSoftwareKeyboard(value, into: field, in: app)
    }
    XCTAssertTrue(passwordFieldMatchesLength(field, expected: value.count), "Password field length did not match")
  }

  /// 소프트웨어 키보드를 직접 눌러야 대문자와 기호가 그대로 들어가고, React Native `onChangeText`도 키 입력을 받는다.
  private func typeOnSoftwareKeyboard(_ value: String, into field: XCUIElement, in app: XCUIApplication) {
    clearField(field)
    focusField(field)
    XCTAssertTrue(app.keyboards.firstMatch.waitForExistence(timeout: 5), "Software keyboard was not shown")
    for character in value {
      enterKeyboardCharacter(character, in: app)
      RunLoop.current.run(until: Date().addingTimeInterval(Self.keystrokeDelay))
    }
    settleInput()
  }

  private func enterKeyboardCharacter(_ character: Character, in app: XCUIApplication) {
    if character == " " {
      XCTAssertTrue(tapKeyboardKey(" ", identifier: "space", in: app), "Software keyboard did not contain a required login character")
      return
    }
    if character.isLetter {
      showLetterKeyboard(in: app)
      if character.isUppercase {
        tapShift(in: app)
      }
      if tapKeyboardKey(String(character).lowercased(), in: app) || tapKeyboardKey(String(character), in: app) {
        return
      }
    } else if tapSymbol(character, in: app) {
      return
    }
    XCTFail("Software keyboard did not contain a required login character. Visible keys: \(visibleKeyboardLabels(in: app))")
  }

  /// `@`와 `.`는 이메일 자판의 글자 면에 있고, 숫자 면에 머문 채로는 찾을 수 없다.
  private func tapSymbol(_ character: Character, in app: XCUIApplication) -> Bool {
    let label = String(character)
    if tapKeyboardKey(label, in: app) {
      return true
    }
    showLetterKeyboard(in: app)
    if tapKeyboardKey(label, in: app) {
      return true
    }
    showNumbersKeyboard(in: app)
    if tapKeyboardKey(label, in: app) {
      return true
    }
    showSymbolsKeyboard(in: app)
    return tapKeyboardKey(label, in: app)
  }

  private func showLetterKeyboard(in app: XCUIApplication) {
    if app.keyboards.keys["q"].exists {
      return
    }
    if tapKeyboardKey("ABC", in: app) || tapKeyboardKey("letters", in: app) {
      settleKeyboardPlane()
      return
    }
    _ = tapKeyboardKey("123", in: app) || tapKeyboardKey("numbers", in: app)
    settleKeyboardPlane()
    _ = tapKeyboardKey("ABC", in: app) || tapKeyboardKey("letters", in: app)
    settleKeyboardPlane()
  }

  private func showNumbersKeyboard(in app: XCUIApplication) {
    if app.keyboards.keys["1"].exists {
      return
    }
    if tapKeyboardKey("123", in: app) || tapKeyboardKey("numbers", in: app) {
      settleKeyboardPlane()
      return
    }
    showLetterKeyboard(in: app)
    _ = tapKeyboardKey("123", in: app) || tapKeyboardKey("numbers", in: app)
    settleKeyboardPlane()
  }

  private func showSymbolsKeyboard(in app: XCUIApplication) {
    showNumbersKeyboard(in: app)
    _ = tapKeyboardKey("#+=", in: app) || tapKeyboardKey("symbols", in: app)
    settleKeyboardPlane()
  }

  private func settleKeyboardPlane() {
    RunLoop.current.run(until: Date().addingTimeInterval(0.2))
  }

  private func visibleKeyboardLabels(in app: XCUIApplication) -> String {
    let keyboard = app.keyboards.firstMatch
    let labels = keyboard.keys.allElementsBoundByIndex.compactMap { key -> String? in
      let label = key.label
      return label.isEmpty || label.hasPrefix("Padding") ? nil : label
    }
    return labels.joined(separator: " ")
  }

  private func tapShift(in app: XCUIApplication) {
    let shift = app.keyboards.buttons["shift"]
    if shift.exists {
      shift.tap()
      return
    }
    _ = tapKeyboardKey("shift", identifier: "shift", in: app)
  }

  private func tapKeyboardKey(_ label: String, identifier: String? = nil, in app: XCUIApplication) -> Bool {
    let keyboard = app.keyboards.firstMatch
    if let identifier {
      let button = keyboard.buttons[identifier]
      if button.exists {
        button.tap()
        return true
      }
      let identifiedKey = keyboard.keys[identifier]
      if identifiedKey.exists {
        identifiedKey.tap()
        return true
      }
    }
    let key = keyboard.keys[label]
    if key.exists {
      key.tap()
      return true
    }
    let button = keyboard.buttons[label]
    if button.exists {
      button.tap()
      return true
    }
    return false
  }

  private func settleInput() {
    RunLoop.current.run(until: Date().addingTimeInterval(Self.focusDelay))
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

  private func passwordFieldHasValue(_ field: XCUIElement) -> Bool {
    guard let current = field.value as? String else { return false }
    return !current.isEmpty && current != field.placeholderValue
  }

  private func passwordFieldMatchesLength(_ field: XCUIElement, expected: Int) -> Bool {
    guard passwordFieldHasValue(field), let current = field.value as? String else { return false }
    let bullets = current.filter { $0 == "\u{2022}" || $0 == "\u{25CF}" }.count
    return (bullets > 0 ? bullets : current.count) == expected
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
