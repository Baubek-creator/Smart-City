// Example: k6 run -e BASE_URL=https://your-domain.example infrastructure/tests/k6-smoke.js
import http from 'k6/http';
import { sleep, check } from 'k6';
export const options={stages:[{duration:'30s',target:10},{duration:'2m',target:25},{duration:'30s',target:0}],
 thresholds:{http_req_duration:['p(95)<1500'],http_req_failed:['rate<0.01']}};
export default function(){
 const base=__ENV.BASE_URL;
 if(!base) throw Error('Set BASE_URL to your own test/staging deployment');
 const response=http.get(`${base}/actuator/health`);
 check(response,{'health returns 200':(r)=>r.status===200});
 sleep(1);
}
