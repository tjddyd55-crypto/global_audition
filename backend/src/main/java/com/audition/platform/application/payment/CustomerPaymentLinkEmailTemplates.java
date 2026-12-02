package com.audition.platform.application.payment;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 고객지원 회신용 복사 텍스트(발송 시스템 없음). 영문 본문은 지시문 원문을 유지한다.
 */
public final class CustomerPaymentLinkEmailTemplates {

    public static final Set<String> LOCALES = Set.of("ko", "en", "mn", "km", "uz", "zh-CN", "zh-TW", "ja");

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_INSTANT.withZone(ZoneOffset.UTC);

    private CustomerPaymentLinkEmailTemplates() {
    }

    public static Map<String, String> build(String locale, String paymentLink, Instant expiresAt) {
        String loc = normalizeLocale(locale);
        String expires = ISO.format(expiresAt);
        String subject = subject(loc);
        String body = body(loc, paymentLink, expires);
        return Map.of(
                "locale", loc,
                "subject", subject,
                "body", body);
    }

    public static String normalizeLocale(String locale) {
        if (locale == null || locale.isBlank()) {
            return "en";
        }
        String raw = locale.trim();
        if (raw.equalsIgnoreCase("zh-CN") || raw.equalsIgnoreCase("zh-cn")) {
            return "zh-CN";
        }
        if (raw.equalsIgnoreCase("zh-TW") || raw.equalsIgnoreCase("zh-tw")) {
            return "zh-TW";
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        return LOCALES.contains(lower) ? lower : "en";
    }

    private static String subject(String locale) {
        return switch (locale) {
            case "ko" -> "GLOBAL AUDITION — 안전한 크레딧 결제";
            case "mn" -> "GLOBAL AUDITION — Найдвартай кредит төлбөр";
            case "km" -> "GLOBAL AUDITION — ការទូទាត់ឥណទានដែលមានសុវត្ថិភាព";
            case "uz" -> "GLOBAL AUDITION — Xavfsiz kredit to‘lovi";
            case "zh-CN" -> "GLOBAL AUDITION — 安全积分支付";
            case "zh-TW" -> "GLOBAL AUDITION — 安全點數付款";
            case "ja" -> "GLOBAL AUDITION — 安全なクレジット決済";
            default -> "GLOBAL AUDITION — Secure Credit Payment";
        };
    }

    private static String body(String locale, String paymentLink, String expiresAt) {
        if ("en".equals(locale)) {
            return """
                    Hello,

                    Thank you for contacting GLOBAL AUDITION Support.

                    To assist you with your payment issue, we have prepared a secure payment link for your account.

                    Please open the link below, sign in to your GLOBAL AUDITION account, and complete your payment using an available payment method.

                    Payment Link: %s
                    Expiration: %s

                    Once your payment is successfully verified, the credits will be added to your existing GLOBAL AUDITION account.

                    If you experience any further difficulties, please contact our support team.

                    GLOBAL AUDITION Support
                    """.formatted(paymentLink, expiresAt).trim();
        }
        String localizedIntro = switch (locale) {
            case "ko" -> """
                    안녕하세요,

                    GLOBAL AUDITION 고객지원을 이용해 주셔서 감사합니다.

                    결제 문제 해결을 위해 계정 전용 안전 결제 링크를 준비했습니다.

                    아래 링크를 열고 GLOBAL AUDITION 계정으로 로그인한 뒤, 사용 가능한 결제 수단으로 결제를 완료해 주세요.
                    """;
            case "mn" -> """
                    Сайн байна уу,

                    GLOBAL AUDITION дэмжлэгт хандсанд баярлалаа.

                    Төлбөрийн асуудлыг шийдвэрлэхийн тулд таны дансанд зориулсан аюулгүй төлбөрийн холбоос бэлдлээ.

                    Доорх холбоосыг нээж GLOBAL AUDITION дансаар нэвтэрч, боломжтой төлбөрийн аргаар төлбөрөө гүйцэтгэнэ үү.
                    """;
            case "km" -> """
                    ជំរាបសួរ,

                    អរគុណដែលបានទាក់ទង GLOBAL AUDITION Support។

                    ដើម្បីជួយបញ្ហាទូទាត់របស់អ្នក យើងបានរៀបចំតំណភ្ជាប់ទូទាត់សុវត្ថិភាពសម្រាប់គណនីរបស់អ្នក។

                    សូមបើកតំណភ្ជាប់ខាងក្រោម ចូលគណនី GLOBAL AUDITION របស់អ្នក ហើយបញ្ចប់ការទូទាត់ដោយប្រើវិធីសាស្ត្រដែលមាន។
                    """;
            case "uz" -> """
                    Assalomu alaykum,

                    GLOBAL AUDITION qo‘llab-quvvatlash xizmatiga murojaat qilganingiz uchun rahmat.

                    To‘lov muammosini hal qilish uchun hisobingiz uchun xavfsiz to‘lov havolasini tayyorladik.

                    Quyidagi havolani oching, GLOBAL AUDITION hisobingizga kiring va mavjud to‘lov usuli bilan to‘lovni yakunlang.
                    """;
            case "zh-CN" -> """
                    您好，

                    感谢您联系 GLOBAL AUDITION 客服。

                    为协助您解决支付问题，我们已为您的账户准备了安全支付链接。

                    请打开下方链接，登录您的 GLOBAL AUDITION 账户，并使用可用的支付方式完成付款。
                    """;
            case "zh-TW" -> """
                    您好，

                    感謝您聯繫 GLOBAL AUDITION 客服。

                    為協助您解決付款問題，我們已為您的帳戶準備安全付款連結。

                    請開啟下方連結，登入您的 GLOBAL AUDITION 帳戶，並使用可用的付款方式完成付款。
                    """;
            case "ja" -> """
                    こんにちは。

                    GLOBAL AUDITION サポートへお問い合わせいただきありがとうございます。

                    お支払いの問題を解決するため、アカウント専用の安全なお支払いリンクをご用意しました。

                    下記リンクを開き、GLOBAL AUDITION アカウントでサインインし、利用可能な決済方法でお支払いを完了してください。
                    """;
            default -> throw new IllegalStateException("unexpected locale");
        };
        String localizedFooter = switch (locale) {
            case "ko" -> """
                    결제 링크: %s
                    만료: %s

                    결제가 성공적으로 확인되면 크레딧이 기존 GLOBAL AUDITION 계정에 추가됩니다.

                    추가 어려움이 있으면 고객지원팀에 다시 문의해 주세요.

                    GLOBAL AUDITION Support
                    """.formatted(paymentLink, expiresAt);
            case "mn" -> """
                    Төлбөрийн холбоос: %s
                    Дуусах хугацаа: %s

                    Төлбөр амжилттай баталгаажсаны дараа кредит таны GLOBAL AUDITION дансанд нэмэгдэнэ.

                    Нэмэлт асуудал гарвал дэмжлэгийн багтайгаа холбогдоно уу.

                    GLOBAL AUDITION Support
                    """.formatted(paymentLink, expiresAt);
            case "km" -> """
                    តំណភ្ជាប់ទូទាត់៖ %s
                    ផុតកំណត់៖ %s

                    នៅពេលការទូទាត់ត្រូវបានផ្ទៀងផ្ទាត់ដោយជោគជ័យ ឥណទាននឹងត្រូវបានបន្ថែមទៅគណនី GLOBAL AUDITION របស់អ្នក។

                    ប្រសិនបើមានការលំបាក់បន្ថែម សូមទាក់ទងធ្នាក់ងារជំនួយរបស់យើង។

                    GLOBAL AUDITION Support
                    """.formatted(paymentLink, expiresAt);
            case "uz" -> """
                    To‘lov havolasi: %s
                    Muddati: %s

                    To‘lovingiz muvaffaqiyatli tasdiqlangach, kreditlar mavjud GLOBAL AUDITION hisobingizga qo‘shiladi.

                    Qo‘shimcha qiyinchilik bo‘lsa, qo‘llab-quvvatlash jamoamizga murojaat qiling.

                    GLOBAL AUDITION Support
                    """.formatted(paymentLink, expiresAt);
            case "zh-CN" -> """
                    支付链接：%s
                    过期时间：%s

                    付款成功验证后，积分将添加到您现有的 GLOBAL AUDITION 账户。

                    如仍有困难，请联系客服团队。

                    GLOBAL AUDITION Support
                    """.formatted(paymentLink, expiresAt);
            case "zh-TW" -> """
                    付款連結：%s
                    到期時間：%s

                    付款成功驗證後，點數將加入您現有的 GLOBAL AUDITION 帳戶。

                    若仍有困難，請聯繫客服團隊。

                    GLOBAL AUDITION Support
                    """.formatted(paymentLink, expiresAt);
            case "ja" -> """
                    お支払いリンク: %s
                    有効期限: %s

                    お支払いが正常に確認されると、クレジットは既存の GLOBAL AUDITION アカウントに追加されます。

                    引き続き問題がある場合は、サポートチームまでご連絡ください。

                    GLOBAL AUDITION Support
                    """.formatted(paymentLink, expiresAt);
            default -> throw new IllegalStateException("unexpected locale");
        };
        return (localizedIntro + "\n\n" + localizedFooter).trim();
    }
}