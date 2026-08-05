<template>
  <div class="page-header">
    <div><div class="eyebrow">RETAILMIND</div><h1>{{ title }}</h1><p v-if="description">{{ description }}</p></div>
    <div class="actions"><slot /></div>
  </div>
</template>
<script setup>defineProps({ title: String, description: String })</script>
<style scoped>
.page-header{display:flex;align-items:flex-start;justify-content:space-between;margin-bottom:22px}.eyebrow{font-size:11px;letter-spacing:.18em;color:#0f766e;font-weight:800}.page-header h1{font-size:25px;margin:4px 0 6px}.page-header p{margin:0;color:#667085}.actions{display:flex;gap:10px;align-items:center}
</style>
