<div align="center">

<img src="docs/icon.webp" width="140" alt="My Phone icon">

# My Phone

**مساعد جهاز وتوفير بيانات عربي/إنجليزي — بلا إذن إنترنت أصلًا**
**An Arabic/English data-saver and device assistant — with no INTERNET permission at all**

</div>

## ما هو؟ / What is it?

My Phone يحظر إنترنت تطبيقات تختارها عبر اتصال محلي داخل الهاتف نفسه:
التطبيقات المحظورة فقط تدخل النفق وتُسقط حزمها، ولا خادم ولا جمع بيانات.
وفوق الحظر: إعدادات لكل تطبيق، ملفات دراسة/عمل/نوم، اختصارات أقسام النظام
مرتبة بمجموعات، معلومات جهاز حقيقية، وتقييم هاتف محسوب من قياساته.

My Phone blocks internet for apps you choose through a local, on-device
connection: only blocked apps enter the tunnel and their packets are dropped.
No server, no data collection. On top of blocking: per-app settings,
study/work/sleep profiles, organised system-settings shortcuts, real device
information, and a phone evaluation computed from its own readings.

## المزايا / Features

- **حظر لكل تطبيق**: مسموح دائمًا / محظور دائمًا / مسموح عند الفتح فقط /
  حسب الجدول والملفات، مهلة خروج، Wi-Fi أو جوال فقط، حد بيانات يومي.
- **Per-app rules**: always allow / always block / allow only while open /
  by schedule and profiles, exit grace, Wi-Fi- or mobile-only, daily limit.
- **ملفات وجدولة**: دراسة/عمل/نوم تفعّل يدويًا أو تلقائيًا، وحظر مجدول عام.
- **Profiles & schedules**: study/work/sleep, manual or automatic, plus a
  general scheduled block.
- **قسم النظام**: 45 اختصارًا بأسماء صادقة في 4 مجموعات (صلاحيات، استخدام،
  شبكات، نظام) مع بحث ومفضلة وآخر ما فتحته — بلا أوامر وبلا صلاحيات مخيفة.
- **System section**: 45 honestly-named shortcuts in 4 groups (permissions,
  usage, networks, system) with search, favourites and recents.
- **أرقام صادقة**: استهلاك اليوم مفصول Wi-Fi/جوال وتنزيل/رفع من عدّاد
  النظام، والتخزين والرام بالمقاس والاسمي التقريبي مع شرح الفرق.
- **Honest numbers**: today's usage split Wi-Fi/mobile and down/up from the
  system counter; storage and RAM measured beside nominal, gap explained.
- **ودجت وبلاطة إعدادات سريعة، تقرير صلاحيات، نسخ احتياطي JSON،**
  مظهر فاتح/داكن/حسب النظام يطبق فورًا، خلفيات قابلة للاختيار،
  عربي RTL وإنجليزي LTR كاملان.
- **Widget, Quick Settings tile, permissions report, JSON backup,**
  instant light/dark/system theme, selectable backgrounds, full Arabic RTL
  and English LTR.

## الخصوصية / Privacy

- لا إذن `INTERNET` في التطبيق أصلًا، فلا شيء يغادر هاتفك.
- No `INTERNET` permission at all, so nothing can leave your phone.
- الأرقام موسومة مقاسة أو تقريبية مع مصدرها ووقت قراءتها.
- Figures are labelled measured or approximate, with source and read time.

## التحميل / Download

حمّل أحدث نسخة رسمية من قسم **Releases** وقارن بصمة SHA-256 المكتوبة
مع كل إصدار قبل التثبيت.

Download the latest official build from **Releases** and compare the
SHA-256 checksum published with each release before installing.

> النسخ الرسمية موقعة بمفتاح المطور وتحمل فحص سلامة إضافيًا غير موجود في
> هذا المستودع. البناء من المصدر ينتج نسخة غير موقعة بمفتاح المطور،
> ولا تثبت فوق النسخة الرسمية.
>
> Official releases are signed with the developer's key and carry an
> additional integrity check that is not part of this repository. A build
> from source is not signed with the developer's key and cannot update an
> official install.

## البناء من المصدر / Building from source

يحتاج JDK 17+ وAndroid SDK (build-tools 34، platform 34). لا Gradle
ولا مكتبات خارجية: Java خالص.

Requires JDK 17+ and the Android SDK (build-tools 34, platform 34).
No Gradle and no external libraries: plain Java.

```bash
export ANDROID_HOME=/path/to/android-sdk
./build.sh            # ينتج build/MyPhone-debug.apk موقعة بمفتاح تطوير محلي
./test.sh             # اختبارات المنطق على JVM
```

## بنية المشروع / Project layout

```
app/src/main/java/com/defha/waffirha/
  MyPhoneApp.java     بدء التطبيق وملتقط الانهيار
  core/               منطق خالص مختبر على JVM (تصنيف، قواعد، تقييم)
  data/               الحفظ ومساعدات المحرك
  protection/         خدمة الحظر المحلية وبلاطة الإعدادات السريعة
  system/             مستقبلات الإقلاع والجدولة والودجت
  ui/                 الواجهة مقسمة بالاهتمام، ملف لكل قسم
app/src/main/res/     الأيقونات والموارد
app/src/test/java/    اختبارات JVM
```

## المساهمة / Contributing

راجع [CONTRIBUTING.md](CONTRIBUTING.md). التعديل مسموح برخصة MIT.

See [CONTRIBUTING.md](CONTRIBUTING.md). Modification is allowed under MIT.

## المطور / Developer

**Dev Mishari** — WhatsApp · Telegram [@TheLoneSpider](https://t.me/TheLoneSpider) ·
[Channel](https://t.me/TheLoneSpiderDev) ·
Instagram [@dev_mishari](https://instagram.com/dev_mishari) ·
YouTube [@thelonespiderdev](https://youtube.com/@thelonespiderdev) ·
GitHub [devmishari2007/MyPhone](https://github.com/devmishari2007/MyPhone)

## الرخصة / License

[MIT](LICENSE) © 2026 Dev Mishari. أيقونات الواجهة Material Symbols
(Apache-2.0) وعلامات التواصل لأصحابها.

## Public source notes

- Developer contact links, including WhatsApp, are public and active.
- Binary icon artwork is replaced here with vector drawables so the repository stays text-only; official builds carry the full-colour artwork.
- The release integrity guard and signing key are not part of this repository (see Guard.java).
