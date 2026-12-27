import test from 'node:test';
import assert from 'node:assert/strict';
import {
  istNow,
  optionalSchedule,
  schedule,
  validateScheduleDate,
} from '../dist/marketplace/marketplace-data.js';

test('IST midnight rollover: 18:29 UTC is 23:59 IST same day; 18:31 UTC is 00:01 IST next day', () => {
  const beforeIstMidnight = Date.UTC(2026, 11, 26, 18, 29, 0);
  const afterIstMidnight = Date.UTC(2026, 11, 26, 18, 31, 0);

  const b = istNow(beforeIstMidnight);
  assert.equal(b.date, '2026-12-26');
  assert.equal(b.minutes, 23 * 60 + 59);

  const a = istNow(afterIstMidnight);
  assert.equal(a.date, '2026-12-27');
  assert.equal(a.minutes, 1);

  // 2026-12-26 is rejected once IST has rolled over to 2026-12-27
  assert.throws(() => validateScheduleDate('2026-12-26', afterIstMidnight), /Previous dates/);
});

test('appointment boundaries 08:59..21:01 IST and same-day elapsed time rejection', () => {
  // 2026-12-27 08:00 IST = 2026-12-27 02:30 UTC
  const now8amIst = Date.UTC(2026, 11, 27, 2, 30, 0);

  // Reject 08:59 and 21:01
  assert.throws(() => schedule('2026-12-27', '08:59', now8amIst), /09:00 AM and 09:00 PM IST/);
  assert.throws(() => schedule('2026-12-27', '21:01', now8amIst), /09:00 AM and 09:00 PM IST/);

  // Accept boundaries 09:00, 12:00, 20:59, 21:00
  assert.deepEqual(schedule('2026-12-27', '09:00', now8amIst), { date: '2026-12-27', time: '09:00' });
  assert.deepEqual(schedule('2026-12-27', '12:00', now8amIst), { date: '2026-12-27', time: '12:00' });
  assert.deepEqual(schedule('2026-12-27', '20:59', now8amIst), { date: '2026-12-27', time: '20:59' });
  assert.deepEqual(schedule('2026-12-27', '21:00', now8amIst), { date: '2026-12-27', time: '21:00' });

  // Same-day elapsed time rejection: at 14:30 IST (09:00 UTC), 14:30 is rejected while 14:45 is accepted
  const now230pmIst = Date.UTC(2026, 11, 27, 9, 0, 0);
  assert.throws(() => schedule('2026-12-27', '14:30', now230pmIst), /future appointment time/);
  assert.deepEqual(schedule('2026-12-27', '14:45', now230pmIst), { date: '2026-12-27', time: '14:45' });
});

test('date-only service requests and worker quotations succeed without time', () => {
  const now8amIst = Date.UTC(2026, 11, 27, 2, 30, 0);
  assert.deepEqual(optionalSchedule('2026-12-28', undefined, now8amIst), { date: '2026-12-28', time: '' });
  assert.deepEqual(optionalSchedule('2026-12-28', '', now8amIst), { date: '2026-12-28', time: '' });
  assert.throws(() => optionalSchedule('2026-12-26', '', now8amIst), /Previous dates/);
});
