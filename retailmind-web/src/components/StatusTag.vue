<template><el-tag :type="statusType(value)" effect="light" round>{{ label || value || '-' }}</el-tag></template>
<script setup>import { statusType } from '@/utils/status'; defineProps({value:String,label:String})</script>
