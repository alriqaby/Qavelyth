# نظرة عامة على مشروع Qavelyth

## 1. ما تم التحقق منه

| البند | القيمة | الدليل |
|---|---|---|
| الاسم | Qavelyth | `res/values`, `app/build.gradle.kts` |
| الحزمة | `com.qavelyth.app` (نسخة التجربة: `com.qavelyth.app.debug`) | build.gradle.kts, evidence/apk.txt |
| الإصدار | 0.5.6 (versionCode 11) | build.gradle.kts |
| المنصة | Android فقط. minSdk 26، targetSdk 36، compileSdk 37 | build.gradle.kts |
| اللغة والإطار | Kotlin 2.4.20، Jetpack Compose (Material3 1.4.0، UI 1.12.0)، AGP 9.3.1، Gradle 9.5.0، JDK 17 | ملفات البناء، evidence/dependencies.txt |
| إطارات متعددة المنصات / خادم | غير موجودة | المستودع |
| المحتوى | ملف واحد `assets/content/a1.json` (580,994 بايت). الوحدة 1 محررة يدوياً داخله، والوحدات 2–12 تُبنى من `content_src/a1/u02..u12.txt` بـ`tools/build_content.py` | الكود |
| قاعدة البيانات | SQLite عبر `SQLiteOpenHelper`: ملف `progress.db` إصدار 1، جدول `lesson_progress(lesson_id, step, completed, best_score)` | Data.kt |
| تخزين آخر | SharedPreferences: `exam` (seed, answers, finished, passed) و`writing` (نص المستخدم) | ExamScreen.kt, Writing.kt |
| الصوت | 936 ملف Ogg/Opus داخل APK، تشغيل بـ`MediaPlayer`، سرعة عادية و0.75 | AudioPlayer.kt, Sentences.kt |
| العمل دون إنترنت | نعم: لا يوجد إذن INTERNET في APK | evidence/apk.txt، وخطوة فحص في CI |
| حجم APK (debug) | 18,357,217 بايت | evidence/apk.txt |
| البناء | GitHub Actions: `audio` ← `build` ← `install-test` (محاكي API 26 و35) على `ubuntu-24.04` | android.yml |
| الاختبارات | 3 اختبارات وحدة (قواعد النجاح)، 6 اختبارات آلية في AppTest، واختبار تصوير في ReportShots. اختبارات الوحدة وlint نجحت في 51774580508 | الكود، السجل |
| التوقيع | APK المنشور debug بمفتاح **يتغير مع كل بناء** (ثلاث بصمات مختلفة في ثلاثة بناءات) | evidence/apk.txt |
| توقيع release | مجهز في CI ويعتمد على 4 أسرار. خطوة release تُتخطى عند غيابها؛ لا يوجد أي APK release منشور | android.yml |
| التحديث | لا يوجد نظام تحديث داخل التطبيق. التنزيل من Artifacts (تُحذف بعد 7 أيام) | android.yml |
| الخدمات الخارجية وقت التشغيل | لا يوجد | لا إذن إنترنت |
| الخدمات وقت البناء | GitHub Actions، Maven/Google، PyPI، download.pytorch.org، Hugging Face (نموذج Kokoro-82M) | android.yml, generate_audio.py |

## 2. هيكل المشروع

```
.github/workflows/android.yml   البناء والاختبار
app/src/main/java/com/qavelyth/app/  11 ملف Kotlin (MainActivity, Screens, LessonScreen, ExamScreen,
                                     ExamRules, Question, Grammar, Sentences, Story, Writing,
                                     Components, Theme, Data, AudioPlayer)
app/src/main/assets/content/a1.json   كل المحتوى
app/src/androidTest, app/src/test     الاختبارات
content_src/a1/   مصادر الوحدات 2–12
tools/            build_content.py, content.py (تحقق), generate_audio.py
ci/               smoke.sh, shots.sh
docs/             AUDIO_LICENSES.md, BUILD_LOG.md
```
الصوت نفسه **غير محفوظ في المستودع**؛ يُولَّد في CI ويُخزَّن في cache/artifact.

## 3. التكاليف المحتملة
- المستخدم في التشغيل: لا شيء (بلا خادم ولا API).
- البناء: المستودع عام ويستخدم مشغلات GitHub القياسية فقط. بحسب سياسة GitHub المعلنة هي مجانية للمستودعات العامة (لم تُفحص صفحة الفوترة في هذا التدقيق). إذا صار المستودع خاصاً تصبح بحصة دقائق محدودة.
- النشر في Google Play: غير موجود في المشروع؛ Play يطلب رسماً لمرة واحدة، وهذا يتعارض مع شرط صفر ريال.
- Firebase: **غير موجود** في الكود.

## 4. التبعيات والتراخيص
- مباشرة: Compose UI/Foundation/Material3، activity-compose 1.13.0. للاختبار: JUnit 4.13.2 (EPL)، androidx.test.
- كل حزم وقت التشغيل في evidence/licenses.tsv رخصتها Apache 2.0 بحسب ملف POM، عدا `com.google.guava:listenablefuture:1.0` التي لا يذكر ملفها رخصة (يلزم تحقق يدوي).
- توليد الصوت: Kokoro-82M (Apache 2.0). حزم بناء فيها GPL/LGPL لا تُوزَّع مع التطبيق (docs/AUDIO_LICENSES.md). ذلك الجدول قديم (2026-12-23).
- **لا يوجد ملف LICENSE** للمستودع، ولا شاشة «تراخيص» داخل التطبيق.
- أيقونة التطبيق صورة قدّمها صاحب المشروع كأيقونة مؤقتة؛ حقوقها **لم يتم التحقق منها**.

## 5. غير متحقق منه
- التشغيل على هاتف حقيقي (الاختبار كله على محاكي).
- جودة النطق بأذن بشرية لكل التسجيلات.
- مراجعة المحتوى من معلم.
- أداء التطبيق (لا توجد قياسات زمن أو ذاكرة).
- بناء release موقّع.

## 6. تناقضات في الوثائق
- README.md يقول «نسخة 0.5.0 … ودرس A1 تجريبي واحد»؛ الواقع 0.5.6 و49 درساً.
- BUILD_LOG.md لا يحوي صفاً لـ0.5.2 (مذكور داخل صف 0.5.3) ولا لـ0.5.5 كصف مستقل (مذكور ضمن 0.5.6).
