<template>
  <div class="app-container">
    <el-alert title="Reservations are read-only until the shared booking writer is enabled."
      type="info" :closable="false" show-icon />
    <div style="margin: 16px 0">
      <el-input v-model="id" placeholder="Reservation ID" style="width: 180px" />
      <el-button @click="find">Find</el-button>
      <el-button @click="load">Refresh</el-button>
    </div>
    <el-table :data="records" v-loading="loading">
      <el-table-column prop="rid" label="ID" />
      <el-table-column prop="rdate" label="Date" />
      <el-table-column prop="facility" label="Facility" />
      <el-table-column prop="venue" label="Venue" />
      <el-table-column prop="period" label="Period" />
      <el-table-column prop="status" label="Status" />
      <el-table-column prop="ruid" label="Member ID" />
    </el-table>
    <el-pagination :current-page="page" :page-size="size" :total="total"
      @current-change="changePage" layout="prev, pager, next, total" />
  </div>
</template>
<script>
import operations from '@/utils/operationsRequest'
export default {
  name: 'ReservationDeal',
  data: () => ({ id: '', page: 1, size: 10, total: 0, records: [], loading: false }),
  mounted() { this.load() },
  methods: {
    changePage(page) { this.page = page; this.load() },
    async load() {
      this.loading = true
      try {
        const res = await operations.get('/ops/v1/reservation/page', { params: { page: this.page, pageSize: this.size } })
        this.records = res.data.data.records
        this.total = res.data.data.total
      } catch (_) { this.records = []; this.total = 0 } finally { this.loading = false }
    },
    async find() {
      if (!/^[1-9][0-9]*$/.test(this.id)) return
      this.loading = true
      try {
        const res = await operations.get('/ops/v1/reservation/findId', { params: { id: this.id } })
        this.records = res.data.data ? [res.data.data] : []
        this.total = this.records.length
      } catch (_) { this.records = []; this.total = 0 } finally { this.loading = false }
    }
  }
}
</script>
