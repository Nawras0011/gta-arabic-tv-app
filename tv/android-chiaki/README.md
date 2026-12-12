# تطبيق التلفزيون مع الترجمة العربية

تطبيق Android TV / Google TV / Fire TV مبني على البرنامج المفتوح [chiaki-ng](https://github.com/streetpea/chiaki-ng) (بث جهاز PS4/PS5 للتلفزيون)، ومضاف له طبقة تعرض ترجمة عربية فوق اللعبة.

## المحتويات
| الملف | الوصف |
|---|---|
| `patches/chiaki-ng.patch` | التعديلات على chiaki-ng: الاسم، الأيقونة، الشاشة الأولى، طبقة الترجمة فوق البث |
| `overlay/` | الملفات الجديدة: الشاشة الأولى، طبقة الترجمة، قراءة النص من الشاشة (ML Kit)، نصوص عربية، أيقونة |
| `prepare.sh` | يجيب chiaki-ng على النسخة 43728af، يطبق التعديلات، وينسخ الملفات و`tv/tv.html` |

## البناء
- على GitHub: تبويب Actions ← `build-tv-apk` ← Run workflow، ثم نزّل `tv-app-debug-apk`.
- على جهازك: Android Studio + NDK + CMake 3.22 + `protoc` و`python3-protobuf`، ثم `./prepare.sh` و`cd build-src/android && ./gradlew assembleDebug`.

## الترخيص
AGPL-3.0، نفس ترخيص chiaki-ng. التطبيق غير تابع لسوني ولا معتمد منها.
