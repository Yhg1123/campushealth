<script setup>
defineProps({ name: String, size: { type: Number, default: 20 } })
const icons={
 sparkles:'m12 3 2.5 6.5L21 12l-6.5 2.5L12 21l-2.5-6.5L3 12l6.5-2.5z M20 2v4 M18 4h4',
 grid:'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z',
 heart:'M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1.1-1.1a5.5 5.5 0 0 0-7.8 7.8L12 21l8.8-8.6a5.5 5.5 0 0 0 0-7.8z',
 pulse:'M2 12h5l3-8 4 16 3-8h5',
 calendar:'M8 2v4 M16 2v4 M3 10h18 M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2 M7 14h2 M15 14h2 M7 18h2',
 chat:'M21 11.5a8.4 8.4 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.4 8.4 0 0 1-3.8-.9L3 21l1.9-5.7A8.4 8.4 0 0 1 4 11.5a8.5 8.5 0 0 1 4.7-7.6 8.4 8.4 0 0 1 3.8-.9h.5a8.5 8.5 0 0 1 8 8z',
 folder:'M3 7V5a2 2 0 0 1 2-2h5l2 3h7a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z M3 10h18',
 clipboard:'M9 4H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2h-4 M9 2h6v4H9z M8 11h8 M8 15h8 M8 19h5',
 chart:'M3 3v18h18 M7 14l4-5 4 3 6-8',
 user:'M20 21v-2a7 7 0 0 0-14 0v2 M12 3a4 4 0 1 0 0 8 4 4 0 0 0 0-8',
 users:'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M9 3a4 4 0 1 0 0 8 4 4 0 0 0 0-8 M22 21v-2a4 4 0 0 0-3-3.9 M16 3.1a4 4 0 0 1 0 7.8',
 hospital:'M5 21V5h14v16 M9 5V2h6v3 M2 21h20 M9 9h6 M12 6v6 M9 21v-5h6v5',
 search:'M21 21l-4.4-4.4 M10.8 3a7.8 7.8 0 1 0 0 15.6 7.8 7.8 0 0 0 0-15.6',
 chevron:'m9 5 7 7-7 7',
 down:'m6 9 6 6 6-6',
 plus:'M12 5v14 M5 12h14',
 check:'m5 12 4 4L19 6',
 close:'m6 6 12 12 M18 6 6 18',
 clock:'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18 M12 7v5l3 2',
 bell:'M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9 M10 21h4',
 shield:'m12 2 8 4v6c0 5-8 10-8 10S4 17 4 12V6z M8 12l3 3 5-6',
 settings:'M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8 M12 2v3 M12 19v3 M2 12h3 M19 12h3 M5 5l2 2 M17 17l2 2 M5 19l2-2 M17 7l2-2',
 image:'M3 3h18v18H3z M3 17l6-6 4 4 3-3 5 5 M16 6h.01',
 log:'M5 3h14v18H5z M8 7h8 M8 11h8 M8 15h5',
 logout:'M9 3H3v18h6 M9 12h13 M18 8l4 4-4 4',
 edit:'m16 3 5 5-12 12-6 1 1-6z M14 5l5 5',
 send:'m22 2-7 20-4-9-9-4z M22 2 11 13',
 leaf:'M20 3C7 1 2 7 5 16s17 6 15-13z M4 21 16 9',
 utensils:'M3 3v6a3 3 0 0 0 6 0V3 M6 3v18 M16 3a3 5 0 1 0 0 10 3 5 0 1 0 0-10 M16 13v8',
 arrow:'M5 12h14 M12 5l7 7-7 7',
 download:'M12 3v12 M6 9l6 6 6-6 M3 16v5h18v-5',
 key:'M15 3a6 6 0 0 0-5.5 8.4L3 18v3h3l2-2h3v-3l1.6-1.6A6 6 0 1 0 15 3 M17 7h.01',
 info:'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18 M12 11v6 M12 7h.01'
}
</script>
<template><svg :width="size" :height="size" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path :d="icons[name]||icons.grid" /></svg></template>
