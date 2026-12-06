# ওয়েবসাইটের পরের কাজ (muhasabah workspace-এর জন্য)

প্রেক্ষাপট: বেশিরভাগ ব্যবহারকারী Android অ্যাপ (`com.muhasabah.app`, ফোল্ডার `D:\Asif\muhasabahapp`, শুধু পড়বেন)
দিয়ে সাইট চালাবেন, ল্যাপটপে খুব কম। অ্যাপ সাইটের পাতার RSC payload পড়ে ও server action ডাকে, তাই
**পাতা/কম্পোনেন্ট/অ্যাকশনের নাম ও prop বদলালে অ্যাপ ভেঙে যেতে পারে** — বদলাতে হলে কী বদলালেন লিখে রাখুন।
অ্যাডমিন প্যাচ, `/dashboard/members`, অ্যাডমিন বার্তা ফোনে পরীক্ষা করা হয়েছে — ঠিক আছে।
আমলনামা জমার নোটিফিকেশন (উস্তাদজি + অ্যাডমিনকে) **রাখুন** — এটা ইচ্ছাকৃত।

ক্রম অনুযায়ী করুন; প্রতিটি ধাপের পর `lint`, `build`, `test` চালান। commit/push ব্যবহারকারী নিজে করবেন।

## ১. অ্যাপে পুশ নোটিফিকেশন (FCM) — সবচেয়ে জরুরি

অ্যাপ বন্ধ থাকলেও বার্তা, নোটিশ, রিভিউ, গ্রুপ মেসেজ ও আমলনামা জমার খবর ফোনে যেতে হবে।
নামাজ/নিষিদ্ধ সময়/সেহরি-ইফতার/বিশেষ দিনের রিমাইন্ডার অ্যাপ নিজেই ফোনে দেয় — **এগুলো FCM-এ পাঠাবেন না** (দুবার আসবে)।

- নতুন Prisma মডেল `FcmToken { id, userId, token (unique), platform, createdAt, updatedAt }`।
- `POST /api/push/fcm` — body `{ "token": string, "platform": "android" }`, লগইন cookie দিয়ে (better-auth session)।
  token থাকলে userId আপডেট করুন, না থাকলে তৈরি করুন। উত্তর `{ "ok": true }`।
- `DELETE /api/push/fcm` — body `{ "token": string }` — লগআউটে অ্যাপ ডাকবে; ওই token মুছে দিন।
- পাঠানো: `firebase-admin` দিয়ে, credential আসবে Vercel env var `FIREBASE_SERVICE_ACCOUNT` (পুরো JSON) থেকে।
  env না থাকলে চুপচাপ বাদ দিন (সাইট যেন না ভাঙে)। key/secret কোডে বা লগে কখনো লিখবেন না।
- `src/lib/notifications.ts`-এর যেখানে bell notification তৈরি হয় (`upsertFor`), সেখানেই প্রাপকদের সব FCM token-এ পাঠান।
  বার্তার ধরন (অ্যাপ ঠিক এগুলোই পড়ে):
  ```
  notification: { title, body }
  data: { url: "<site path, যেমন /dashboard/messages>", title, body, kind: "MESSAGE|NOTICE|REVIEW|SUBMIT|GROUP|STREAK" }
  android: { priority: "high", notification: { channelId: "general" } }
  ```
- `messaging/registration-token-not-registered` বা invalid-token ত্রুটি এলে সেই token মুছে দিন।
- গ্রুপ চ্যাটের মেসেজেও (যেখানে এখন web-push/bell যায়) একইভাবে পাঠান; প্রেরককে বাদ দিন।
- পরীক্ষার জন্য উস্তাদজির `/api/push/test`-এ নিজের FCM token-এ একটি টেস্ট পাঠানোর ব্যবস্থা রাখুন।
- শেষে জানান: endpoint দুটির ঠিক রূপ আর Vercel-এ কোন env var বসাতে হবে (মান নয়, শুধু নাম)।

## ২. ডেটা ও নিরাপত্তা

- লগইনে rate limit (IP + ইমেইল ধরে, যেমন ১৫ মিনিটে ১০ বার)। অ্যাপও একই better-auth `/api/auth/sign-in/email` ডাকে —
  সীমা পেরোলে স্পষ্ট বাংলা বার্তা দিন (HTTP 429)।
- ইমেইল পরিবর্তনে প্রতি ব্যবহারকারী throttle।
- লিডারবোর্ডের হরের হিসাব ঠিক করুন (অ্যাপের "সদস্যরা" ট্যাবও এটা দেখায়)।
- "ওজর" সুইচ চাপলে আমলনামা ফর্মের অসেভ তথ্য যেন মুছে না যায়।

## ৩. মোবাইলে (ব্রাউজারে) যাচাই

ফোনের মাপে (৩৭৫px) লগইন করে দেখুন: হোমের বাটন ও হেডার মেনু, অ্যাডমিন সদস্যের মেনু, `/dashboard/members`,
থিম বদলালে লোগো/বাটনের রং। যা ভাঙা পাবেন ঠিক করুন।

## ৪. পরে (এখন নয়)

PWA বন্ধ করা — অ্যাপ প্রকাশের পরে, আর "নেট ছাড়া কুরআন" পাতা যেন আলাদাভাবে কাজ করে।
