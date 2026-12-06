# ওয়েবসাইটে যা করতে হবে (muhasabah workspace-এর জন্য নির্দেশনা)

এই লেখাটি `D:\Asif\muhasabah` (Next.js ওয়েবসাইট) workspace-এ দিন। প্যাচ ফাইলগুলো অ্যাপের ফোল্ডারে আছে,
সেখান থেকে শুধু পড়তে হবে: `D:\Asif\muhasabahapp\docs\website-admin\`। বিস্তারিত ব্যাখ্যা একই ফোল্ডারের `README.md`-তে।

## কাজ

তিনটি প্যাচ এই ক্রমেই লাগাতে হবে (প্রতিটি আগেরটির উপর নির্ভর করে):

```powershell
cd D:\Asif\muhasabah
git apply --check D:\Asif\muhasabahapp\docs\website-admin\admin-role.patch
git apply D:\Asif\muhasabahapp\docs\website-admin\admin-role.patch
git apply D:\Asif\muhasabahapp\docs\website-admin\grid-one-year.patch
git apply D:\Asif\muhasabahapp\docs\website-admin\everyone-and-admin-messages.patch
npx prisma generate
npm run lint
npm run build
```

- লাইন-এন্ডিং নিয়ে `--check` আপত্তি করলে `git apply --ignore-whitespace …` দিয়ে চালান।
- ডাটাবেস MongoDB: নতুন ঐচ্ছিক ফিল্ড `User.amalAdmin` (Boolean?), migration লাগবে না।
- lint/build-এ ত্রুটি এলে ঠিক করুন, কিন্তু নিচের আচরণ যেন বদলে না যায়।
- commit/push ব্যবহারকারী নিজে করবেন (Vercel তখন deploy করবে)।

## এর পরে ওয়েবসাইটে যা থাকতে হবে (পরীক্ষার তালিকা)

1. **অ্যাডমিন ক্ষমতা**: উস্তাদজি `/dashboard/admin/members` থেকে সদস্যকে "অ্যাডমিন ক্ষমতা" দিতে পারবেন
   (server action `setAmalAdmin(userId, allowed)`, `src/lib/actions/admin-users.ts`)। নাম বদলাবেন না — অ্যাপ এই নামেই ডাকে।
2. **অ্যাডমিন**: `/dashboard/ustad`, `/dashboard/ustad/reviews`, `/dashboard/ustad/messages` খুলতে পারেন; যেকোনো সদস্যের
   খাতায় মন্তব্য দিতে পারেন; কেউ আমলনামা জমা দিলে নোটিফিকেশন পান। নোটিশ, আমল আইটেম, ব্যবহারকারী ও সাইট সেটিংস শুধু উস্তাদজির।
3. **বার্তা**: অ্যাডমিন নিজেকে ছাড়া সব সদস্যকে বার্তা দিতে পারেন; সাধারণ সদস্য শুধু নিজের কথোপকথনে (উস্তাদজির সঙ্গে)।
4. **সবার আমলনামা**: নতুন পাতা `/dashboard/members` — যেকোনো লগইন করা সদস্য সবার আজকের অবস্থা ও ৭ দিনের ধারা দেখবেন
   (client component `MemberBoard`, prop `members`, `readOnly`); `/dashboard/amalnama/grid?member=<id>` দিয়ে যে কারো খাতা
   শুধু-দেখা মোডে খুলবে। যারা "আমলনামা গোপন রাখুন" চালু করেছেন তাঁদেরটা কেউ দেখবেন না (উস্তাদজি/অ্যাডমিনও নয়)।
5. **১ বছরের খাতা**: `?days=all` সর্বোচ্চ ৩৬৬ দিন।
6. `/dashboard` পাতায় `UserMenu`-এর prop `amalAdmin` থাকে (অ্যাপ এটা দেখে অ্যাডমিন চেনে)।

**অ্যাপের দিক থেকে জরুরি:** উপরের পাতা/অ্যাকশন/কম্পোনেন্টের নাম (`setAmalAdmin`, `MemberBoard`, `UserMenu.amalAdmin`,
`/dashboard/members`) বদলাবেন না। বদলাতে হলে কী বদলেছে তা লিখে রাখুন, অ্যাপও সেই অনুযায়ী বদলাতে হবে।

কাজ শেষে ব্যবহারকারীকে জানান: কোন প্যাচ লেগেছে, lint/build-এর ফল, আর কিছু বদলাতে হলে কী।
