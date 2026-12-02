import { deepMergeMessages } from '../../../web/src/shared/i18n/mergeMessages'
import type { NativeLocaleCode } from './catalogs'

type MessageTree = Record<string, unknown>

const COPY: Record<NativeLocaleCode, { payments: Record<string, string> }> = {
  ko: {
    payments: {
      iapTestCheckout: '이 주문은 테스트/샌드박스 결제입니다. 실제 스토어 청구(LIVE)가 아닙니다.',
      iapLiveCheckout: '서버에서 LIVE 인앱 결제가 허용되어 있습니다. LIVE 주문만 실제 스토어 청구입니다.',
      iapOrderEnvTest: '이 주문 환경: TEST (샌드박스/테스트). 서버 주문 모드와 일치합니다.',
      iapOrderEnvLive: '이 주문 환경: LIVE. 실제 스토어 청구가 이루어집니다.',
      iapRecoveryOffer: '완료되지 않은 스토어 구매가 있습니다. 다시 결제하지 말고 서버 검증을 재시도하세요.',
      returnToApply: '오디션 지원 화면으로',
      iapWaiting: '스토어 응답을 기다리는 중입니다. 이 화면을 닫지 마세요.',
      iapCatalogWaiting: '인앱 상품 연결을 확인하는 중입니다.',
      iapStoreLookupWaiting: '스토어 상품 가격을 확인하는 중입니다.',
      iapStoreLookupFailed: '스토어 상품을 불러오지 못했습니다. 다시 시도해 주세요.',
      iapCatalogFailed: '인앱 상품 목록을 불러오지 못했습니다. 다시 시도해 주세요.',
      iapRuntimeFailed: '인앱 결제 가능 여부를 확인하지 못했습니다. 다시 시도해 주세요.',
      iapChannelInactive: '{channel} 인앱 결제가 꺼져 있습니다. 이 앱은 다른 결제수단을 열지 않습니다.',
      iapMappingMissing: '이 패키지는 현재 스토어 상품과 연결되어 있지 않아 구매할 수 없습니다.',
      iapCancelledHint: '결제는 진행되지 않았습니다. 아래 스토어 구매 버튼으로 다시 시도할 수 있습니다.',
      iapPendingStore: '스토어가 결제를 아직 처리 중입니다. 처리가 끝나기 전에는 크레딧이 반영되지 않습니다. 잠시 후 크레딧 화면에서 잔액을 확인해 주세요.',
      iapAlreadyOwned: '스토어에 같은 구매가 이미 있습니다. 다시 결제하지 말고 크레딧 화면에서 잔액을 확인해 주세요.',
      iapStoreProductUnavailable: '스토어에서 이 상품을 찾을 수 없습니다. 가격과 지급량은 바뀌지 않습니다.',
      iapStoreUnavailable: '스토어 결제 서비스에 연결하지 못했습니다. 잠시 후 스토어 구매 버튼으로 다시 시도할 수 있습니다.',
      iapStoreRequestFailed: '스토어 결제를 시작하지 못했습니다. 아래 스토어 구매 버튼으로 다시 시도할 수 있습니다.',
      iapProductMismatch: '스토어가 다른 상품 결과를 반환했습니다. 크레딧은 반영하지 않았습니다.',
      iapStoreRetryHint: '다른 결제수단은 열리지 않습니다.',
    },
  },
  en: {
    payments: {
      iapTestCheckout: 'This order is a test or sandbox purchase. It is not a live store charge.',
      iapLiveCheckout: 'LIVE in-app checkout is enabled on the server. Only LIVE orders charge the store for real.',
      iapOrderEnvTest: 'Order environment: TEST (sandbox). Matches the server order mode.',
      iapOrderEnvLive: 'Order environment: LIVE. The store will charge for real.',
      iapRecoveryOffer: 'An unfinished store purchase was found. Do not pay again—retry server verification.',
      returnToApply: 'Back to audition apply',
      iapWaiting: 'Waiting for the store to respond. Stay on this screen.',
      iapCatalogWaiting: 'Checking the in-app product link.',
      iapStoreLookupWaiting: 'Checking the store product price.',
      iapStoreLookupFailed: 'The store product could not be loaded. Try again.',
      iapCatalogFailed: 'The in-app product list could not be loaded. Try again.',
      iapRuntimeFailed: 'Could not check whether in-app purchase is available. Try again.',
      iapChannelInactive: '{channel} in-app purchase is turned off. This app will not open another payment method.',
      iapMappingMissing: 'This pack is not linked to a store product, so it cannot be purchased.',
      iapCancelledHint: 'The payment did not go through. You can try again with the store purchase button below.',
      iapPendingStore: 'The store is still processing this purchase. Credits are not added until the store finishes. Check the balance on the credits screen later.',
      iapAlreadyOwned: 'The store already has this purchase. Do not pay again. Check the balance on the credits screen.',
      iapStoreProductUnavailable: 'The store could not find this product. The price and credit amount are unchanged.',
      iapStoreUnavailable: 'Could not reach the store billing service. You can try the store purchase button again later.',
      iapStoreRequestFailed: 'The store purchase did not start. You can try again with the store purchase button below.',
      iapProductMismatch: 'The store returned a different product. Credits were not applied.',
      iapStoreRetryHint: 'Another payment method will not be opened.',
    },
  },
  mn: {
    payments: {
      iapTestCheckout: 'Энэ захиалга нь тест/sandbox төлбөр. Бодит дэлгүүрийн LIVE төлбөр биш.',
      iapLiveCheckout: 'Сервер LIVE апп доторх төлбөрийг зөвшөөрсөн. LIVE захиалга л бодит дэлгүүрт төлнө.',
      iapOrderEnvTest: 'Захиалгын орчин: TEST. Серверийн горимтой таарна.',
      iapOrderEnvLive: 'Захиалгын орчин: LIVE. Бодит дэлгүүрт төлнө.',
      iapRecoveryOffer: 'Дуусаагүй худалдан авалт байна. Дахин бүү төлж, серверийн баталгааг дахин оролдоно уу.',
      returnToApply: 'Аудиці горим руу буцах',
      iapWaiting: 'Дэлгүүрийн хариуг хүлээж байна. Энэ дэлгэцийг битгий хаагаарай.',
      iapCatalogWaiting: 'Апп доторх бүтээгдэхүүний холбоосыг шалгаж байна.',
      iapStoreLookupWaiting: 'Дэлгүүрийн бүтээгдэхүүний үнийг шалгаж байна.',
      iapStoreLookupFailed: 'Дэлгүүрийн бүтээгдэхүүнийг ачаалж чадсангүй. Дахин оролдоно уу.',
      iapCatalogFailed: 'Апп доторх бүтээгдэхүүний жагсаалтыг ачаалж чадсангүй. Дахин оролдоно уу.',
      iapRuntimeFailed: 'Апп доторх төлбөр боломжтой эсэхийг шалгаж чадсангүй. Дахин оролдоно уу.',
      iapChannelInactive: '{channel} апп доторх төлбөр унтраалттай. Энэ апп өөр төлбөрийн хэрэгсэл нээхгүй.',
      iapMappingMissing: 'Энэ багц дэлгүүрийн бүтээгдэхүүнтэй холбогдоогүй тул худалдан авах боломжгүй.',
      iapCancelledHint: 'Төлбөр хийгдсэнгүй. Доорх дэлгүүрийн товчоор дахин оролдож болно.',
      iapPendingStore: 'Дэлгүүр төлбөрийг боловсруулсаар байна. Дуусахаас өмнө кредит нэмэгдэхгүй. Дараа нь кредитийн дэлгэцээс үлдэгдлийг шалгана уу.',
      iapAlreadyOwned: 'Дэлгүүрт энэ худалдан авалт аль хэдийн байна. Дахин бүү төлнө үү. Кредитийн дэлгэцээс үлдэгдлийг шалгана уу.',
      iapStoreProductUnavailable: 'Дэлгүүр энэ бүтээгдэхүүнийг олсонгүй. Үнэ ба кредитийн хэмжээ өөрчлөгдөөгүй.',
      iapStoreUnavailable: 'Дэлгүүрийн төлбөрийн үйлчилгээнд холбогдож чадсангүй. Дараа нь дэлгүүрийн товчоор дахин оролдож болно.',
      iapStoreRequestFailed: 'Дэлгүүрийн төлбөр эхлээгүй. Доорх товчоор дахин оролдож болно.',
      iapProductMismatch: 'Дэлгүүр өөр бүтээгдэхүүн буцаасан. Кредит нэмэгдээгүй.',
      iapStoreRetryHint: 'Өөр төлбөрийн хэрэгсэл нээгдэхгүй.',
    },
  },
  km: {
    payments: {
      iapTestCheckout: 'ការបញ្ជាទិញនេះជាការទូទាត់សាកល្បង/sandbox។ វាមិនមែនជាការគិតថ្លៃ LIVE តាមហាងទេ។',
      iapLiveCheckout: 'ម៉ាស៊ីនមេអនុញ្ញាត LIVE។ តែ LIVE ទើបគិតប្រាក់ពិត។',
      iapOrderEnvTest: 'បរិយាកាសលំដាប់: TEST។ ត្រូវនឹងម៉ាស៊ីនមេ។',
      iapOrderEnvLive: 'បរិយាកាសលំដាប់: LIVE។ ហាងគិតប្រាក់ពិត។',
      iapRecoveryOffer: 'មានការទិញមិនទាន់បញ្ចប់។ កុំទូទាត់ម្តងទៀត សូមសាកល្បងផ្ទៀងផ្ទាត់ម្តងទៀត។',
      returnToApply: 'ត្រឡប់ទៅដាក់ពាក្យសម្តែង',
      iapWaiting: 'កំពុងរង់ចាំការឆ្លើយតបពីហាង។ សូមកុំបិទអេក្រង់នេះ។',
      iapCatalogWaiting: 'កំពុងពិនិត្យការភ្ជាប់ផលិតផលក្នុងកម្មវិធី។',
      iapStoreLookupWaiting: 'កំពុងពិនិត្យតម្លៃផលិតផលហាង។',
      iapStoreLookupFailed: 'មិនអាចផ្ទុកផលិតផលហាងបានទេ។ សូមព្យាយាមម្តងទៀត។',
      iapCatalogFailed: 'មិនអាចផ្ទុកបញ្ជីផលិតផលក្នុងកម្មវិធីបានទេ។ សូមព្យាយាមម្តងទៀត។',
      iapRuntimeFailed: 'មិនអាចពិនិត្យថាការទិញក្នុងកម្មវិធីអាចប្រើបានឬទេ។ សូមព្យាយាមម្តងទៀត។',
      iapChannelInactive: 'ការទិញក្នុងកម្មវិធី {channel} ត្រូវបានបិទ។ កម្មវិធីនេះមិនបើកមធ្យោបាយទូទាត់ផ្សេងទេ។',
      iapMappingMissing: 'កញ្ចប់នេះមិនបានភ្ជាប់ជាមួយផលិតផលហាងទេ ដូច្នេះមិនអាចទិញបានទេ។',
      iapCancelledHint: 'ការទូទាត់មិនបានដំណើរការទេ។ អ្នកអាចព្យាយាមម្តងទៀតដោយប៊ូតុងទិញតាមហាងខាងក្រោម។',
      iapPendingStore: 'ហាងកំពុងដំណើរការការទិញនេះ។ ក្រេឌីតមិនត្រូវបានបន្ថែមទេ រហូតដល់ហាងបញ្ចប់។ សូមពិនិត្យសមតុល្យនៅអេក្រង់ក្រេឌីតពេលក្រោយ។',
      iapAlreadyOwned: 'ហាងមានការទិញនេះរួចហើយ។ សូមកុំទូទាត់ម្តងទៀត។ ពិនិត្យសមតុល្យនៅអេក្រង់ក្រេឌីត។',
      iapStoreProductUnavailable: 'ហាងរកផលិតផលនេះមិនឃើញទេ។ តម្លៃ និងចំនួនក្រេឌីតមិនបានផ្លាស់ប្តូរទេ។',
      iapStoreUnavailable: 'មិនអាចភ្ជាប់សេវាទូទាត់ហាងបានទេ។ អ្នកអាចព្យាយាមប៊ូតុងទិញតាមហាងម្តងទៀតពេលក្រោយ។',
      iapStoreRequestFailed: 'ការទិញតាមហាងមិនបានចាប់ផ្តើមទេ។ អ្នកអាចព្យាយាមម្តងទៀតដោយប៊ូតុងខាងក្រោម។',
      iapProductMismatch: 'ហាងបានត្រឡប់ផលិតផលផ្សេង។ ក្រេឌីតមិនត្រូវបានបន្ថែមទេ។',
      iapStoreRetryHint: 'មធ្យោបាយទូទាត់ផ្សេងមិនត្រូវបានបើកទេ។',
    },
  },
  uz: {
    payments: {
      iapTestCheckout: 'Bu buyurtma test/sandbox toʻlovidir. Haqiqiy doʻkon LIVE toʻlovi emas.',
      iapLiveCheckout: 'Server LIVE xaridga ruxsat beradi. Faqat LIVE buyurtmalar haqiqiy toʻlov.',
      iapOrderEnvTest: 'Buyurtma muhiti: TEST. Server rejimi bilan mos.',
      iapOrderEnvLive: 'Buyurtma muhiti: LIVE. Doʻkon haqiqiy toʻlaydi.',
      iapRecoveryOffer: 'Yakunlanmagan xarid bor. Qayta toʻlamang, tasdiqlashni qayta urinib koʻring.',
      returnToApply: 'Ariza ekraniga qaytish',
      iapWaiting: 'Doʻkon javobi kutilmoqda. Bu ekranni yopmang.',
      iapCatalogWaiting: 'Ilova ichidagi mahsulot bogʻlanishi tekshirilmoqda.',
      iapStoreLookupWaiting: 'Doʻkon mahsuloti narxi tekshirilmoqda.',
      iapStoreLookupFailed: 'Doʻkon mahsulotini yuklab boʻlmadi. Qayta urinib koʻring.',
      iapCatalogFailed: 'Ilova ichidagi mahsulot roʻyxatini yuklab boʻlmadi. Qayta urinib koʻring.',
      iapRuntimeFailed: 'Ilova ichidagi xarid mumkinligini tekshirib boʻlmadi. Qayta urinib koʻring.',
      iapChannelInactive: '{channel} ilova ichidagi xaridi oʻchirilgan. Bu ilova boshqa toʻlov usulini ochmaydi.',
      iapMappingMissing: 'Bu paket doʻkon mahsulotiga bogʻlanmagan, shuning uchun sotib boʻlmaydi.',
      iapCancelledHint: 'Toʻlov amalga oshmadi. Pastdagi doʻkon tugmasi bilan qayta urinib koʻrishingiz mumkin.',
      iapPendingStore: 'Doʻkon bu xaridni hali qayta ishlayapti. Doʻkon tugatmaguncha kredit qoʻshilmaydi. Keyinroq kredit ekranida qoldiqni tekshiring.',
      iapAlreadyOwned: 'Doʻkonda bu xarid allaqachon bor. Qayta toʻlamang. Kredit ekranida qoldiqni tekshiring.',
      iapStoreProductUnavailable: 'Doʻkon bu mahsulotni topa olmadi. Narx va kredit miqdori oʻzgarmagan.',
      iapStoreUnavailable: 'Doʻkon toʻlov xizmatiga ulanib boʻlmadi. Keyinroq doʻkon tugmasi bilan qayta urinib koʻrishingiz mumkin.',
      iapStoreRequestFailed: 'Doʻkon xaridi boshlanmadi. Pastdagi tugma bilan qayta urinib koʻrishingiz mumkin.',
      iapProductMismatch: 'Doʻkon boshqa mahsulot qaytardi. Kredit qoʻshilmadi.',
      iapStoreRetryHint: 'Boshqa toʻlov usuli ochilmaydi.',
    },
  },
  'zh-CN': {
    payments: {
      iapTestCheckout: '此订单是测试/沙盒支付，不是商店的 LIVE 实际扣款。',
      iapLiveCheckout: '服务器已允许 LIVE 内购，仅 LIVE 订单会真实扣款。',
      iapOrderEnvTest: '订单环境：TEST（沙盒），与服务器一致。',
      iapOrderEnvLive: '订单环境：LIVE，将进行真实扣款。',
      iapRecoveryOffer: '发现未完成的商店购买，请勿重复付款，请重试服务器验证。',
      returnToApply: '返回报名页面',
      iapWaiting: '正在等待商店响应。请不要离开此画面。',
      iapCatalogWaiting: '正在确认应用内商品对应关系。',
      iapStoreLookupWaiting: '正在确认商店商品价格。',
      iapStoreLookupFailed: '无法加载商店商品。请重试。',
      iapCatalogFailed: '无法加载应用内商品列表。请重试。',
      iapRuntimeFailed: '无法确认应用内购买是否可用。请重试。',
      iapChannelInactive: '{channel} 应用内购买已关闭。本应用不会打开其他支付方式。',
      iapMappingMissing: '此套餐未关联商店商品，因此无法购买。',
      iapCancelledHint: '支付未进行。可使用下方的商店购买按钮再次尝试。',
      iapPendingStore: '商店仍在处理此次购买。商店完成前不会计入信用点。请稍后在信用点画面查看余额。',
      iapAlreadyOwned: '商店中已有相同购买。请不要再次付款，并在信用点画面查看余额。',
      iapStoreProductUnavailable: '商店找不到此商品。价格和发放数量没有改变。',
      iapStoreUnavailable: '无法连接商店支付服务。稍后可再次使用商店购买按钮。',
      iapStoreRequestFailed: '商店购买未能开始。可使用下方的商店购买按钮再次尝试。',
      iapProductMismatch: '商店返回了其他商品。信用点未入账。',
      iapStoreRetryHint: '不会打开其他支付方式。',
    },
  },
  'zh-TW': {
    payments: {
      iapTestCheckout: '此訂單是測試/沙盒付款，不是商店的 LIVE 實際扣款。',
      iapLiveCheckout: '伺服器已允許 LIVE 內購，僅 LIVE 訂單會真實扣款。',
      iapOrderEnvTest: '訂單環境：TEST（沙盒），與伺服器一致。',
      iapOrderEnvLive: '訂單環境：LIVE，將進行真實扣款。',
      iapRecoveryOffer: '發現未完成的商店購買，請勿重複付款，請重試伺服器驗證。',
      returnToApply: '返回報名頁面',
      iapWaiting: '正在等待商店回應。請不要離開此畫面。',
      iapCatalogWaiting: '正在確認應用程式內商品對應。',
      iapStoreLookupWaiting: '正在確認商店商品價格。',
      iapStoreLookupFailed: '無法載入商店商品。請再試一次。',
      iapCatalogFailed: '無法載入應用程式內商品清單。請再試一次。',
      iapRuntimeFailed: '無法確認應用程式內購買是否可用。請再試一次。',
      iapChannelInactive: '{channel} 應用程式內購買已關閉。本應用程式不會開啟其他付款方式。',
      iapMappingMissing: '此方案未連結商店商品，因此無法購買。',
      iapCancelledHint: '付款未進行。可使用下方的商店購買按鈕再試一次。',
      iapPendingStore: '商店仍在處理此次購買。商店完成前不會計入信用點。請稍後在信用點畫面查看餘額。',
      iapAlreadyOwned: '商店已有相同購買。請不要再次付款，並在信用點畫面查看餘額。',
      iapStoreProductUnavailable: '商店找不到此商品。價格與發放數量沒有改變。',
      iapStoreUnavailable: '無法連線商店付款服務。稍後可再次使用商店購買按鈕。',
      iapStoreRequestFailed: '商店購買未能開始。可使用下方的商店購買按鈕再試一次。',
      iapProductMismatch: '商店回傳了其他商品。信用點未入帳。',
      iapStoreRetryHint: '不會開啟其他付款方式。',
    },
  },
  ja: {
    payments: {
      iapTestCheckout: 'この注文はテスト/サンドボックス決済です。ストアの LIVE 課金ではありません。',
      iapLiveCheckout: 'サーバーで LIVE アプリ内課金が有効です。LIVE 注文のみ実課金されます。',
      iapOrderEnvTest: '注文環境: TEST（サンドボックス）。サーバーと一致します。',
      iapOrderEnvLive: '注文環境: LIVE。実際のストア課金が行われます。',
      iapRecoveryOffer: '未完了のストア購入があります。再購入せずサーバー検証を再試行してください。',
      returnToApply: '応募画面に戻る',
      iapWaiting: 'ストアの応答を待っています。この画面を閉じないでください。',
      iapCatalogWaiting: 'アプリ内商品の対応を確認しています。',
      iapStoreLookupWaiting: 'ストア商品の価格を確認しています。',
      iapStoreLookupFailed: 'ストア商品を読み込めませんでした。もう一度お試しください。',
      iapCatalogFailed: 'アプリ内商品一覧を読み込めませんでした。もう一度お試しください。',
      iapRuntimeFailed: 'アプリ内購入が利用できるか確認できませんでした。もう一度お試しください。',
      iapChannelInactive: '{channel} のアプリ内購入はオフです。このアプリは別の支払い方法を開きません。',
      iapMappingMissing: 'このパックはストア商品に紐づいていないため購入できません。',
      iapCancelledHint: '支払いは行われていません。下のストア購入ボタンでもう一度試せます。',
      iapPendingStore: 'ストアがこの購入を処理中です。完了するまでクレジットは反映されません。しばらくしてからクレジット画面で残高を確認してください。',
      iapAlreadyOwned: 'ストアに同じ購入が既にあります。再度支払わず、クレジット画面で残高を確認してください。',
      iapStoreProductUnavailable: 'ストアでこの商品が見つかりません。価格と付与量は変わっていません。',
      iapStoreUnavailable: 'ストアの決済サービスに接続できませんでした。しばらくしてからストア購入ボタンでもう一度試せます。',
      iapStoreRequestFailed: 'ストア購入を開始できませんでした。下のストア購入ボタンでもう一度試せます。',
      iapProductMismatch: 'ストアが別の商品を返しました。クレジットは反映していません。',
      iapStoreRetryHint: '別の支払い方法は開きません。',
    },
  },
}

type LocaleResources = Partial<Record<NativeLocaleCode, { translation: MessageTree }>>

/** 웹 카탈로그의 기존 결제 문구는 유지하고, 출시 준비용 상태 문구만 얹는다. */
export function applyIapCheckoutCopy<T extends LocaleResources>(resources: T): T {
  const next = { ...resources }
  for (const locale of Object.keys(COPY) as NativeLocaleCode[]) {
    const current = resources[locale]
    if (!current) continue
    next[locale] = {
      ...current,
      translation: deepMergeMessages(current.translation, COPY[locale]),
    }
  }
  return next
}

export function iapCheckoutCopyKeys(): string[] {
  return Object.keys(COPY.en.payments).sort()
}

export function iapCheckoutCopyLocales(): NativeLocaleCode[] {
  return Object.keys(COPY) as NativeLocaleCode[]
}

export function iapCheckoutCopyText(locale: NativeLocaleCode, key: string): string {
  return COPY[locale].payments[key] ?? ''
}
