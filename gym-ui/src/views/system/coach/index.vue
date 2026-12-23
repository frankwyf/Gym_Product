<template>
  <div>
    <el-table :data="coaches" style="width: 100%">
      <el-table-column prop="cid" label="Coach ID" />
      <el-table-column prop="cname" label="Name" />
      <el-table-column prop="intro" label="Introduction" />
      <el-table-column prop="certifications" label="Certifications" />
    </el-table>
  </div>
</template>

<script>
import axios from '@/utils/operationsRequest'
const GYM_API = '/ops/v1'

export default {
  data() {
    return {
      coaches: [],
    };
  },
  mounted() {
    axios.get(`${GYM_API}/until/coaches`).then((response) => {
      this.coaches = response.data.data;
    }).catch(() => { this.coaches = [] });
  },
};
</script>
