<template>
  <span class="kitchen-mark" aria-hidden="true">
    <svg viewBox="0 0 24 24" width="68%" height="68%" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" fill="none">
      <path d="M5.5 13.9a4.5 4.5 0 0 1 .6-9 4.7 4.7 0 0 1 1.4.2 5.2 5.2 0 0 1 9 0 4.5 4.5 0 1 1 2 8.8v5.2a1.8 1.8 0 0 1-1.8 1.8H7.3a1.8 1.8 0 0 1-1.8-1.8zM5.5 17h13M12 17v-4.2M9 17l-.7-3M15 17l.7-3"/>
    </svg>
  </span>
</template>

<style scoped>
.kitchen-mark {
  display: inline-grid;
  place-items: center;
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  color: white;
  background: var(--color-primary);
  border-radius: 32%;
}
</style>
