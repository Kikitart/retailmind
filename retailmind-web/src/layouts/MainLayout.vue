<template>
  <el-container class="shell">
    <el-aside :width="app.collapsed ? '76px' : '232px'" class="aside">
      <div class="brand"><div class="brand-mark">R</div><div v-show="!app.collapsed"><strong>RetailMind</strong><span>智能补货决策平台</span></div></div>
      <el-menu router :default-active="$route.path" :collapse="app.collapsed" class="menu">
        <template v-for="item in menuItems" :key="item.path"><el-menu-item v-if="allowed(item)" :index="item.path"><el-icon><component :is="item.meta.icon" /></el-icon><template #title>{{ item.meta.title }}</template></el-menu-item></template>
      </el-menu>
      <button class="collapse" @click="app.collapsed=!app.collapsed"><el-icon><Fold v-if="!app.collapsed"/><Expand v-else/></el-icon><span v-show="!app.collapsed">收起导航</span></button>
    </el-aside>
    <el-container>
      <el-header class="header">
        <div class="breadcrumb"><span>工作台</span><el-icon><ArrowRight /></el-icon><strong>{{ $route.meta.title }}</strong></div>
        <div class="header-right">
          <el-tooltip content="消息中心"><el-badge :value="app.unreadCount" :hidden="!app.unreadCount"><el-button circle @click="$router.push('/notifications')"><el-icon><Bell /></el-icon></el-button></el-badge></el-tooltip>
          <el-dropdown @command="onCommand"><div class="user"><el-avatar :size="34">{{ auth.user?.realName?.slice(0,1) || 'R' }}</el-avatar><div><strong>{{ auth.user?.realName || auth.user?.username }}</strong><span>{{ auth.user?.roleName || auth.user?.roleCode }}</span></div><el-icon><ArrowDown /></el-icon></div><template #dropdown><el-dropdown-menu><el-dropdown-item command="logout"><el-icon><SwitchButton /></el-icon>退出登录</el-dropdown-item></el-dropdown-menu></template></el-dropdown>
        </div>
      </el-header>
      <el-main class="main"><router-view /></el-main>
    </el-container>
  </el-container>
</template>
<script setup>
import { computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useAppStore } from '@/stores/app'
import { connectSse } from '@/utils/sse'
import { ElMessage } from 'element-plus'
const router=useRouter(), auth=useAuthStore(), app=useAppStore(); const controller=new AbortController()
const menuItems=computed(()=>router.options.routes.find(r=>r.path==='/').children.map(r=>({path:`/${r.path}`,meta:r.meta})))
const allowed=(item)=>!item.meta.roles || item.meta.roles.includes(auth.user?.roleCode)
const onCommand=async(cmd)=>{if(cmd==='logout'){await auth.logout(); router.replace('/login')}}
onMounted(async()=>{ if(!auth.user) await auth.fetchMe(); app.refreshUnread(); connectSse('/notifications/stream',{signal:controller.signal,onEvent:({data})=>{app.refreshUnread(); if(data?.title) ElMessage.info(data.title)}}) })
onUnmounted(()=>controller.abort())
</script>
<style scoped>
.shell{height:100vh}.aside{background:#0f1f24;color:#fff;transition:width .2s;display:flex;flex-direction:column}.brand{height:72px;display:flex;align-items:center;gap:12px;padding:0 16px;border-bottom:1px solid rgba(255,255,255,.08)}.brand-mark{width:40px;height:40px;border-radius:12px;display:grid;place-items:center;background:linear-gradient(135deg,#14b8a6,#0f766e);font-size:21px;font-weight:800}.brand strong{display:block;font-size:18px}.brand span{font-size:11px;color:#9fb1b6}.menu{flex:1;border:0;background:transparent;padding:12px 8px}.menu :deep(.el-menu-item){color:#b9c8cc;border-radius:9px;margin:4px 0}.menu :deep(.el-menu-item:hover){background:#17343a;color:#fff}.menu :deep(.el-menu-item.is-active){background:#0f766e;color:#fff}.menu:not(.el-menu--collapse){width:100%}.collapse{height:50px;border:0;border-top:1px solid rgba(255,255,255,.08);background:transparent;color:#9fb1b6;display:flex;align-items:center;gap:10px;padding:0 25px;cursor:pointer}.header{height:66px;background:#fff;border-bottom:1px solid #e5e9ef;display:flex;align-items:center;justify-content:space-between;padding:0 26px}.breadcrumb{display:flex;align-items:center;gap:8px;color:#98a2b3;font-size:13px}.breadcrumb strong{color:#344054}.header-right{display:flex;align-items:center;gap:16px}.user{display:flex;align-items:center;gap:9px;cursor:pointer}.user strong{display:block;font-size:13px}.user span{display:block;color:#98a2b3;font-size:11px;margin-top:2px}.main{padding:0;background:#f4f7f8;overflow:auto}
</style>
