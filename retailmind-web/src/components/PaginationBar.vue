<template><div class="pager"><el-pagination background layout="total, sizes, prev, pager, next" :total="Number(total||0)" :current-page="Number(page||1)" :page-size="Number(size||20)" :page-sizes="[10,20,50,100]" @update:current-page="$emit('changePage',$event)" @update:page-size="$emit('changeSize',$event)" /></div></template>
<script setup>defineProps({total:[Number,String],page:[Number,String],size:[Number,String]}); defineEmits(['changePage','changeSize'])</script>
<style scoped>.pager{display:flex;justify-content:flex-end;padding-top:18px}</style>
