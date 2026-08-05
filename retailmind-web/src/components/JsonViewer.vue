<template><pre class="code-panel">{{ safeJson(value) }}</pre></template>
<script setup>import { safeJson } from '@/utils/format'; defineProps({value:[String,Object,Array]})</script>
