<template>
  <div class="user-shell">
    <div class="user-page">
      <router-view />
    </div>
    <van-tabbar route fixed placeholder safe-area-inset-bottom>
      <van-tabbar-item replace to="/m/home" icon="shop-o">首页</van-tabbar-item>
      <van-tabbar-item replace to="/m/community" icon="chat-o">社区</van-tabbar-item>
      <van-tabbar-item replace to="/m/cart" icon="shopping-cart-o">购物车</van-tabbar-item>
      <van-tabbar-item replace to="/m/orders" icon="orders-o">订单</van-tabbar-item>
      <van-tabbar-item replace to="/m/mine" icon="user-o">我的</van-tabbar-item>
    </van-tabbar>
  </div>
</template>
