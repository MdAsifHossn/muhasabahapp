# ওয়েবসাইটের জন্য প্রম্পট — পাতা দ্রুত খোলা

(এটা `D:\Asif\muhasabah` প্রজেক্টে কাজ করা Claude-কে দিন।)

```text
এই Next.js সাইটের (amalnama.vercel.app, Prisma + MongoDB, Vercel) লগইন-করা পাতাগুলো ধীরে খোলে। অ্যাপ থেকে মাপা হয়েছে (RSC অনুরোধ): হেডার ০.৩–০.৪৫ সেকেন্ডে আসে, কিন্তু পুরো ডেটা আসতে লাগে:
- /dashboard: ১.৫–২.৬ সেকেন্ড (৭০ KB)
- /dashboard/amalnama/grid?days=7: ২–৬ সেকেন্ড (২৩৬ KB)
- /dashboard/members: ১.৯–৫ সেকেন্ড (৫৩ KB)
- /dashboard/amalnama: ০.৭–০.৯ সেকেন্ড
তাই সময়টা যাচ্ছে সার্ভারের ডাটাবেসের কাজে। দেখা কারণগুলো নিচে, বেশি প্রভাবের ক্রমে। প্রতিটা ঠিক করো, আচরণ বা দেখানো তথ্য বদলাবে না। প্রোডাকশন ডাটাবেসে কোনো স্ক্রিপ্ট চালাবে না।

১. স্ট্রিক ক্যাশ প্রতিবার মুছে যায়।
- src/lib/actions/amalnama.ts-এর revalidateAmalnama() কল করে revalidateTag(STREAK_CACHE_TAG, { expire: 0 })। ফলে যে-কেউ আমলনামা সেভ করলেই সবার স্ট্রিক ক্যাশ মুছে যায়, ক্যাশ প্রায় কখনো কাজে লাগে না।
- সমাধান: ব্যবহারকারী-ভিত্তিক ট্যাগ (যেমন streaks:<userId>)। সেভ করলে শুধু তার নিজের ট্যাগ মুছবে। দলের (members) ক্যাশে ছোট সময়ভিত্তিক revalidate দাও।

২. একজনের স্ট্রিক বের করতে পুরো ইতিহাস পড়া হয় (src/lib/streaks.ts, computePrayerStreakFor)।
- প্রথমে findFirst (সবচেয়ে পুরোনো এন্ট্রি), তারপর সেখান থেকে আজ পর্যন্ত সব এন্ট্রি responses সহ। এই লেখা সময়ের সাথে শুধু বাড়বেই।
- সবচেয়ে ভালো সমাধান: User-এ prayerStreakCurrent, prayerStreakBest (আর দরকার হলে prayerStreakDate) রাখো।
  - আমলনামা সেভ করার action-এ সেগুলো হালনাগাদ করো; loadFreshPrayerStreak সেখানে আগেই চলে।
  - পাতাগুলো শুধু এই ঘর পড়বে।
  - পুরোনো ব্যবহারকারীদের জন্য একবার চালানোর মতো একটা স্ক্রিপ্ট দাও, যা আমি নিজে চালাব।
- অন্তত: পড়া সীমিত করো (যেমন শেষ ৩৬৫ দিন) আর findFirst বাদ দাও।

৩. সদস্য পাতা (/dashboard/members)।
- loadPrayerStreaks সব সদস্যের ১ বছরের এন্ট্রি responses সহ আনে। সমাধান: ২ নম্বরের সংরক্ষিত স্ট্রিক।
- শেষ জমার দিন বের করতে groupBy সবার পুরো ইতিহাস ঘাঁটে। সমাধান: User-এ lastSubmittedAt রাখো (সেভের সময় হালনাগাদ), অথবা তারিখের সীমা দাও।

৪. খাতা পাতা (grid)।
- ৫–৬টা অপেক্ষা একটার পর একটা চলে: requireUser → member → pickerMembers → report + streak → comments।
  - pickerMembers-কে member-এর সাথে একসাথে চালাও।
  - comments-কে report/streak-এর সাথে Promise.all-এ চালাও।
  - টেবিলের অংশটা <Suspense>-এ রাখো, যাতে উপরের অংশ আগে দেখা যায়।
- ২৩৬ KB হওয়ার কারণ: components/amalnama/grid-view.tsx সার্ভার কম্পোনেন্ট হওয়ায় প্রতিটা ঘর লম্বা Tailwind class আর title সহ RSC-তে যায়।
  - সমাধান: ক্লায়েন্টে টেবিল আঁকো, ছোট ডেটা থেকে। প্রতি সারির জন্য id, title, unit আর ঘরগুলোর অবস্থা ছোট কোডে (যেমন "d", "m", "p", "x" বা সংখ্যা)। class নামগুলো ক্লায়েন্ট কম্পোনেন্টে থাকবে।
  - লক্ষ্য: ৫–১০ গুণ ছোট payload।
  - সাবধান: Android অ্যাপ এই পাতার RSC ডেটা পড়ে (props-এর নাম আর গঠন)। গঠন বদলালে নতুন props-এর নাম ও আকার একটা ছোট নোটে লিখে দাও, যাতে অ্যাপ মিলিয়ে নিতে পারি। পুরোনো props হঠাৎ সরাবে না, অ্যাপ আপডেট না হওয়া পর্যন্ত রেখে দাও।

৫. /dashboard।
- তিন ধাপে অপেক্ষা হয়: requireUser → user + timings → চারটার Promise.all।
  - getSession / requireUser (src/lib/permissions.ts) যেন gender আর joinedAt-ও আনে। তাহলে page.tsx-এর আলাদা user query বাদ দিয়ে সব এক Promise.all-এ চালানো যাবে।
- ustadhReview.findFirst-এর জন্য index: @@index([memberId, isVisibleToMember, updatedAt])
- notices (src/lib/notices.ts) কে unstable_cache-এ রাখো, audience অনুযায়ী key, আর notice action-এ ট্যাগ মুছবে।
- loadMemberReport-কে ব্যবহারকারী-ট্যাগসহ ক্যাশ করা যায়।

৬. প্রতিটা পাতায় সাধারণ খরচ।
- permissions.ts প্রতিবার ব্যবহারকারীকে আবার পড়ে। শুধু session.user.id লাগে এমন query-গুলো এর সাথে একসাথে শুরু করো।
- /api/notifications (NotificationBell) প্রতিবার পাতা বদলালে ৩টা query করে। count আর তালিকা একসাথে (Promise.all) করো, আর দরকার হলে ১৫–৩০ সেকেন্ডের ক্যাশ দাও।

৭. /dashboard/amalnama।
- amalItem.findMany সবার জন্য একই, তাই unstable_cache + "amal-items" ট্যাগে রাখো।
- আমল যোগ, সম্পাদনা, ক্রম বদল, চালু/বন্ধ আর সিঙ্কের action-এ সেই ট্যাগ মুছবে।

৮. index (prisma/schema.prisma)।
- DailyAmalEntry: @@index([userId, status, date])
- UstadhReview: @@index([memberId, isVisibleToMember, updatedAt])

৯. Region।
- vercel.json-এ কোনো region দেওয়া নেই (ডিফল্ট iad1, আমেরিকা)। MongoDB Atlas অন্য region-এ থাকলে প্রতিটা ডাটাবেস রাউন্ড-ট্রিপে ১০০–২৫০ ms যায়। ৫–৭টা ক্রমিক রাউন্ড-ট্রিপে শুধু এতেই ১–২ সেকেন্ড।
- Atlas কোন region-এ আছে আমাকে জিজ্ঞেস করো। তারপর vercel.json-এ "regions" দিয়ে Vercel function-কে সেই region-এ (বা সবচেয়ে কাছেরটায়) রাখো।

শেষে npm run lint আর npm run build চালাও। কোন পাতায় কত query কমল তার একটা ছোট তালিকা দাও।
```
