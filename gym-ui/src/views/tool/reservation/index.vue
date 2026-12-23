<template>
  <div class="app-container">
    <el-form inline :model="slot">
      <el-form-item label="Venue ID"><el-input-number v-model="slot.venueId" :min="1" /></el-form-item>
      <el-form-item label="Date"><el-date-picker v-model="slot.date" type="date" value-format="yyyy-MM-dd" /></el-form-item>
      <el-form-item label="Period"><el-input-number v-model="slot.period" :min="1" :max="8" /></el-form-item>
      <el-button @click="block">Block remaining places</el-button>
    </el-form>
    <div style="margin: 16px 0">
      <el-input-number v-model="blockId" :min="1" />
      <el-button @click="unblock">Unblock ID for venue above</el-button>
    </div>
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
  data: () => ({ id: '', page: 1, size: 10, total: 0, records: [], loading: false,
    slot: { venueId: 1, date: '', period: 1 }, blockId: 1 }),
  mounted() { this.load() },
  methods: {
    changePage(page) { this.page = page; this.load() },
    async block() {
      if (!this.slot.date) return this.$message.error('Select a date.')
      try {
        await this.$confirm('Block all remaining places in this slot?')
        const response = await operations.post('/ops/v1/reservation/block', this.slot)
        this.blockId = response.data.data
        this.load()
      } catch (_) { /* Cancel or request error. */ }
    },
    async unblock() {
      try {
        await this.$confirm('Remove this block?')
        await operations.put('/ops/v1/reservation/unblock', null,
          { params: { venueId: this.slot.venueId, blockId: this.blockId } })
        this.load()
      } catch (_) { /* Cancel or request error. */ }
    },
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
