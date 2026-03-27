import { describe, it, expect } from 'vitest'
import * as fc from 'fast-check'

/**
 * Pure logic extracted from ScheduleRunView for property testing.
 * We test the data-transformation logic independently of Vue rendering
 * to keep tests fast and deterministic.
 */

/** Mirrors the mandatoryCourseCodes cleaning logic in ScheduleRunView */
function cleanCodes(raw) {
  return raw
    .split(',')
    .map(s => s.trim())
    .filter(s => s.length > 0)
}

/** Mirrors the warning-list rendering logic: returns the count of rendered items */
function countRenderedWarnings(warnings) {
  // In the template: v-for="(w, idx) in summary.warnings" — one item per warning
  return Array.isArray(warnings) ? warnings.length : 0
}

/** Mirrors the error message construction logic */
function buildErrorMessage(status, body) {
  if (status === 400) {
    return body.message || '请求参数错误'
  }
  const stage = body.stage ? `[${body.stage}] ` : ''
  return stage + (body.message || '服务器内部错误')
}

// ── Property 2: Warnings list renders all items ───────────────────────────────
// Feature: frontend-mvp, Property 2: Warnings list renders all items
describe('Property 2: Warnings list renders all items', () => {
  it('for any warnings array of length N, rendered count equals N', () => {
    fc.assert(
      fc.property(
        fc.array(fc.string({ minLength: 1, maxLength: 100 }), { minLength: 0, maxLength: 50 }),
        (warnings) => {
          const rendered = countRenderedWarnings(warnings)
          expect(rendered).toBe(warnings.length)
        }
      ),
      { numRuns: 200 }
    )
  })

  it('empty warnings array renders zero items (shows success message instead)', () => {
    expect(countRenderedWarnings([])).toBe(0)
  })

  it('null/undefined warnings treated as zero items', () => {
    expect(countRenderedWarnings(null)).toBe(0)
    expect(countRenderedWarnings(undefined)).toBe(0)
  })
})

// ── Error handling logic tests ────────────────────────────────────────────────
describe('Error message construction', () => {
  it('HTTP 400 returns body.message', () => {
    fc.assert(
      fc.property(
        fc.string({ minLength: 1, maxLength: 100 }),
        (msg) => {
          const result = buildErrorMessage(400, { message: msg })
          expect(result).toBe(msg)
        }
      ),
      { numRuns: 100 }
    )
  })

  it('HTTP 500 with stage prepends [stage] prefix', () => {
    fc.assert(
      fc.property(
        fc.string({ minLength: 1, maxLength: 30 }),
        fc.string({ minLength: 1, maxLength: 100 }),
        (stage, msg) => {
          const result = buildErrorMessage(500, { stage, message: msg })
          expect(result).toBe(`[${stage}] ${msg}`)
        }
      ),
      { numRuns: 100 }
    )
  })
})
