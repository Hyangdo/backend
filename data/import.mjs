import { readFileSync } from 'node:fs'
import { createHash } from 'node:crypto'

const rows = file => readFileSync(new URL(file, import.meta.url), 'utf8')
  .trimEnd().split(/\r?\n/).map(line => line.split('\t'))
const regions = rows('regions.tsv')
const codes = new Set(regions.map(row => row[0]))
const places = new Map()

function coordinates(lat, lng) {
  if (!(lat >= 33 && lat <= 39 && lng >= 124 && lng <= 132)) throw Error('국내 좌표 범위 오류')
  return [Number(lat), Number(lng)]
}

function add(code, source, ref, category, name, address, image, lat, lng) {
  if (!codes.has(code) || !name?.trim() || !ref) throw Error('잘못된 장소 정보 ' + ref)
  places.set(source + ':' + ref, [code, source, ref, category, name.trim(), address || null,
    /^https?:\/\/\S+$/i.test(image) ? image : null, ...coordinates(lat, lng)])
}

for (const [code, source, name, address, lat, lng] of rows('places.tsv')) {
  // 표준데이터는 고유 ID가 없어 좌표 보정 후에도 유지되는 이름과 주소를 사용한다.
  const ref = 'std-' + createHash('sha256').update(JSON.stringify([name,address])).digest('hex').slice(0,40)
  add(code, source, ref, source === 'TOUR' ? 'ATTRACTION' : 'SPECIALTY', name, address, null, lat, lng)
}

// 한국관광공사 KorService2 응답 파일을 페이지별로 추가할 수 있다.
for (const path of process.argv.slice(2)) {
  const body = JSON.parse(readFileSync(path, 'utf8')).response.body
  if (Number(body.totalCount) === 0) continue
  for (const p of body.items.item) {
    const code = String(p.lDongRegnCd) + String(p.lDongSignguCd).padStart(3, '0')
    if (!p.contentid || !/^(12|14|15|25|28|32|38|39)$/.test(p.contenttypeid)) throw Error('관광 유형 또는 ID 오류')
    add(code, 'TOUR', String(p.contentid), String(p.contenttypeid) === '39' ? 'FOOD' : 'ATTRACTION',
      p.title, p.addr1, p.firstimage || p.firstimage2, p.mapy, p.mapx)
  }
}

// SQL 모드나 원문 따옴표에 영향받지 않도록 문자열을 UTF-8 바이트로 출력한다.
function literal(value) {
  if (value === null) return 'NULL'
  if (typeof value === 'number' && Number.isFinite(value)) return String(value)
  return 'CONVERT(0x' + Buffer.from(value).toString('hex') + ' USING utf8mb4)'
}

function upsert(table, columns, records, keys) {
  const update = columns.filter(c => !keys.includes(c)).map(c => c + '=incoming.' + c)
  for (let i = 0; i < records.length; i += 250) {
    const values = records.slice(i,i+250).map(row => '(' + row.map(literal).join(',') + ')')
    console.log('INSERT INTO '+table+' ('+columns+') VALUES\n'+values.join(',\n')+
      ' AS incoming ON DUPLICATE KEY UPDATE '+update+';')
  }
}

console.log('START TRANSACTION;')
upsert('region', ['region_code','sido_name','sigungu_name','population','center_lat','center_lng'],
  regions.map(([code,sido,gu,n,lat,lng]) => {
    if (!/^\d{5}$/.test(code) || !/^\d+$/.test(n) || !sido || !gu) throw Error('지역 정보 오류')
    return [code,sido,gu,Number(n),...coordinates(lat,lng)]
  }), ['region_code'])
upsert('public_place', ['region_code','source','source_ref','category','name','address','image_url','lat','lng'],
  [...places.values()], ['source','source_ref'])
console.log('COMMIT;')
