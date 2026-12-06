# অ্যাডমিন (আমল-অ্যাডমিন) ক্ষমতা — ওয়েবসাইটের জন্য প্যাচ

এই প্যাচ (`admin-role.patch`) ওয়েবসাইটে (`D:\Asif\muhasabah`) একটি নতুন সুইচ যোগ করে।
যেমন উস্তাদজি এখন কোনো সদস্যকে "গ্রুপ তৈরির অনুমতি" দিতে পারেন, ঠিক তেমনি এখন
**"অ্যাডমিন ক্ষমতা"** দিতে পারবেন।

## এটি কী করে

অ্যাডমিন **সদস্যই থাকেন** — নিজের আমলনামা আগের মতোই পূরণ করেন। এর সঙ্গে তিনি:

1. **সবার আমলনামা দেখতে পারেন** — `/dashboard/ustad` (সদস্যদের আজকের অবস্থা), যেকোনো সদস্যের
   আমলের খাতা/গ্রিড (`/dashboard/amalnama/grid?member=…`) এবং সদস্যের দিনের আমলনামা
   (`/dashboard/amalnama?member=…`, **শুধু দেখা যায়** — সম্পাদনা, লক খোলা বা মুছে ফেলা যায় না)।
   যে সদস্য "আমলনামা গোপন" চালু রেখেছেন, তার আমলনামা উস্তাদজির মতোই অ্যাডমিনও দেখতে পান না।
2. **মতামত দিতে পারেন** — রিভিউ লেখা (`/dashboard/ustad/reviews`) ও গ্রিডে মন্তব্য রাখা।
   নিজের লেখা রিভিউ/মন্তব্য নিজে মুছতে পারেন। নিজেকে বা উস্তাদজিকে রিভিউ/মন্তব্য দিতে পারেন না।
3. **নোটিফিকেশন পান** — কোনো সদস্য দিনের আমলনামা প্রথমবার "জমা" দিলে বেল-আইকনে নোটিফিকেশন আর
   (চালু থাকলে) ফোনে ওয়েব-পুশ আসে। আগে জমার কোনো নোটিফিকেশন ছিল না, তাই এখন **উস্তাদজিও** এটি পাবেন।
   একই সদস্যের একই দিনের জন্য একটিই নোটিফিকেশন (আবার সংশোধন করলে নতুন আসে না)।
   গোপন আমলনামার জমা কাউকে জানানো হয় না।

অ্যাডমিন যা **পারেন না** (শুধু উস্তাদজি): ব্যবহারকারী ব্যবস্থাপনা, রোল, পাসওয়ার্ড, সাইকেল,
আমল আইটেম, নোটিশ, সদস্যদের বার্তা, সাইটের চেহারা/সেটিংস, অ্যাকাউন্ট মুছে ফেলা, অন্যের আমলনামা
সম্পাদনা/মুছে ফেলা।

চালু করবেন যেভাবে: উস্তাদজি → **ব্যবহারকারী ব্যবস্থাপনা** (`/dashboard/admin/members`) → সদস্যের কার্ডে
**"অ্যাডমিন ক্ষমতা"** সুইচ। অ্যাডমিন হলে কার্ডে "অ্যাডমিন" ব্যাজ দেখা যাবে, আর সেই সদস্যের মেনুতে
"অ্যাডমিন প্যানেল" অংশ আসবে।

## কীভাবে প্রয়োগ করবেন

PowerShell-এ, ওয়েবসাইটের ফোল্ডার থেকে:

```powershell
cd D:\Asif\muhasabah
git apply --check D:\Asif\muhasabahapp\docs\website-admin\admin-role.patch   # আগে পরীক্ষা
git apply D:\Asif\muhasabahapp\docs\website-admin\admin-role.patch
```

- প্যাচটি আপনার বর্তমান ফাইলের লাইন-এন্ডিং (কিছু ফাইল CRLF, কিছু LF) মিলিয়ে বানানো।
  যদি `--check` লাইন-এন্ডিং নিয়ে আপত্তি করে, তাহলে `git apply --ignore-whitespace …` দিয়ে চালান।
- এরপর Prisma client নতুন করে তৈরি করুন (নতুন `amalAdmin` ফিল্ডের জন্য):

```powershell
npx prisma generate
```

- ডাটাবেস MongoDB, তাই কোনো migration লাগে না — নতুন ফিল্ডটি ঐচ্ছিক (`Boolean?`), পুরনো সদস্যদের
  ক্ষেত্রে না থাকলে "অ্যাডমিন নয়" ধরা হয়। নতুন index নেই, তাই `prisma db push` বাধ্যতামূলক নয়
  (চালালেও ক্ষতি নেই: `npm run db:push`)।
- পরীক্ষা: `npm run lint` ও `npm run build` (build নিজেই `prisma generate` চালায়)।
- তারপর স্বাভাবিকভাবে commit করে push করুন — Vercel নিজে deploy করবে
  (Vercel-এর build-এও `prisma generate && next build` চলে)।


## ১ বছরের আমলের খাতা (`grid-one-year.patch`)

এখন খাতার "সব সময়" সর্বোচ্চ শেষ ১২০ দিন দেখায়। এই ছোট প্যাচ সেটা ৩৬৬ দিন (১ বছর) করে —
অ্যাপের "মাস অনুযায়ী" অপশনে তখন গত ১২ মাসের যেকোনো মাস বেছে দেখা ও প্রিন্ট করা যাবে।
ডাটা আগে থেকেই ডাটাবেসে আছে, শুধু দেখানোর সীমা বাড়ছে। অ্যাডমিন প্যাচের পরে লাগান:

```powershell
cd D:Asifmuhasabah
git apply D:Asifmuhasabahappdocswebsite-admingrid-one-year.patch
```

বদলায় শুধু `src/app/dashboard/(shell)/amalnama/grid/page.tsx`-এর `MAX_ALL_DAYS = 120` → `366`।

## সবাই সবার আমলনামা দেখবে + অ্যাডমিন বার্তা পাঠাবে (`everyone-and-admin-messages.patch`)

আগের দুটি প্যাচের **পরে** লাগান (ক্রম: `admin-role` → `grid-one-year` → এটি):

```powershell
cd D:Asifmuhasabah
git apply D:Asifmuhasabahappdocswebsite-admineveryone-and-admin-messages.patch
```

এটি যা করে:

- **সবার আমলনামা**: নতুন পাতা `/dashboard/members` — প্রত্যেক সদস্য সবার আজকের জমার অবস্থা, ৭ দিনের ধারা ও
  খাতা (শুধু দেখা) দেখতে পারবেন। যারা "আমলনামা গোপন রাখুন" চালু করেছেন, তাঁদেরটা দেখা যাবে না।
  মেনুতে "সবার আমলনামা" লিংক যোগ হয়। খাতার পাতায় (`/dashboard/amalnama/grid?member=…`) সবাই সদস্য বেছে দেখতে পারবেন;
  মন্তব্য করা আগের মতোই শুধু উস্তাদজি ও অ্যাডমিনের।
- **অ্যাডমিন বার্তা**: অ্যাডমিন এখন "সদস্যদের বার্তা" (`/dashboard/ustad/messages`) খুলে নিজেকে ছাড়া সব সদস্যকে
  বার্তা দিতে ও তাঁদের কথোপকথন দেখতে পারবেন। অ্যাডমিনের নিজের কথোপকথন আগের মতো উস্তাদজির সঙ্গে থাকে।
  সাধারণ সদস্যরা আগের মতো শুধু উস্তাদজিকে (নিজের কথোপকথনে) লিখতে পারবেন।
  সদস্য বার্তা পাঠালে উস্তাদজির সঙ্গে অ্যাডমিনরাও নোটিফিকেশন পাবেন; অ্যাডমিন লিখলে সদস্য দেখবেন "… (অ্যাডমিন) বার্তা পাঠিয়েছেন"।
  বার্তা মুছে দেওয়া (moderation) ও "পড়া হয়েছে" চিহ্ন শুধু উস্তাদজির হাতেই থাকে।

বদলানো ফাইল: `src/lib/permissions.ts` (`canStaffThread`), `src/lib/messages.ts`, `src/lib/actions/messages.ts`,
`src/lib/notifications.ts`, `src/app/dashboard/(shell)/ustad/messages/page.tsx`, `src/app/dashboard/(shell)/amalnama/grid/page.tsx`,
`src/components/ustad/member-board.tsx` (`readOnly`), `src/components/layout/dashboard-nav.tsx`, নতুন `src/app/dashboard/(shell)/members/page.tsx`।

তিনটি প্যাচ লাগানোর পর একবার `npx prisma generate`, তারপর `npm run lint` ও `npm run build` চালিয়ে commit/push করুন।

## যে ফাইলগুলো বদলেছে

| ফাইল | কী বদলেছে |
|---|---|
| `prisma/schema.prisma` | `User.amalAdmin Boolean? @default(false)` |
| `src/lib/permissions.ts` | session-এ `amalAdmin`; নতুন `isAmalAdmin()`, `canReview()`, `requireReviewer()` |
| `src/lib/actions/admin-users.ts` | নতুন action `setAmalAdmin(userId, allowed)` (শুধু উস্তাদজি) |
| `src/components/admin/user-manager.tsx` | "অ্যাডমিন ক্ষমতা" সুইচ ও "অ্যাডমিন" ব্যাজ |
| `src/app/dashboard/(shell)/admin/members/page.tsx` | `amalAdmin` ফিল্ড পড়ে কার্ডে পাঠায় |
| `src/lib/actions/admin.ts` | `saveReview` / `deleteReview` এখন অ্যাডমিনও পারেন; নিজেকে/উস্তাদজিকে রিভিউ নিষেধ |
| `src/lib/actions/amalnama.ts` | `addAmalComment` অ্যাডমিনও পারেন; প্রথম জমায় নোটিফিকেশন |
| `src/lib/notifications.ts` | নতুন `notifyAmalnamaSubmitted()` (ধরন `SUBMIT`), প্রাপক: উস্তাদজি + অ্যাডমিন |
| `src/components/layout/notification-bell.tsx` | `SUBMIT` নোটিফিকেশনের আইকন |
| `src/app/dashboard/(shell)/ustad/page.tsx` | অ্যাডমিনও খুলতে পারেন; নোটিশ/আমল আইটেম লিংক শুধু উস্তাদজির |
| `src/app/dashboard/(shell)/ustad/reviews/page.tsx` | অ্যাডমিনও খুলতে পারেন (নিজের লেখা রিভিউ দেখেন) |
| `src/app/dashboard/(shell)/amalnama/grid/page.tsx` | অ্যাডমিন যেকোনো সদস্যের গ্রিড দেখেন ও মন্তব্য করেন |
| `src/components/amalnama/grid-view.tsx` | অ্যাডমিনের জন্য "আজকের আমল দেখুন" লিংক |
| `src/app/dashboard/(shell)/amalnama/page.tsx` | অ্যাডমিনের জন্য সদস্যের আমলনামা শুধু-দেখার মোড |
| `src/app/dashboard/(shell)/page.tsx` | হোমে "অ্যাডমিন প্যানেল" কার্ড |
| `src/app/dashboard/(shell)/layout.tsx` | `amalAdmin` মেনু/নেভিগেশনে পাঠানো |
| `src/components/layout/dashboard-nav.tsx` | মেনুতে "অ্যাডমিন প্যানেল" অংশ |
| `src/components/layout/user-menu.tsx` | অ্যাকাউন্ট মেনুতে "অ্যাডমিন প্যানেল" লিংক |

## অ্যাপের জন্য (তথ্য)

`/dashboard` পাতার RSC payload-এ client component `UserMenu`, `DashboardNav` ও `MobileBottomNav`-এর
prop `amalAdmin` (`true`/`false`) থাকে। অ্যাডমিন হলে হোম পাতায় "অ্যাডমিন প্যানেল" লেখা কার্ড থাকে
("উস্তাদ প্যানেল" নয়)।
