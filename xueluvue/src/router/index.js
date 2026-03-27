import { createRouter, createWebHistory } from 'vue-router'
import ScheduleRunView from '../views/ScheduleRunView.vue'
import ScheduleQueryView from '../views/ScheduleQueryView.vue'

const routes = [
  { path: '/', redirect: '/run' },
  { path: '/run',   component: ScheduleRunView },
  { path: '/query', component: ScheduleQueryView }
]

export default createRouter({
  history: createWebHistory(),
  routes
})
