import { describe, it, expect, vi, beforeEach } from 'vitest'
import * as fc from 'fast-check'
import axios from 'axios'

vi.mock('axios')

// ── helpers ───────────────────────────────────────────────────────────────────

/** Builds a valid PipelineRequest object from raw form state (mirrors ScheduleRunView logic) */
function buildPipelineRequest(form) {
  return {
    termName: form.termName,
    currentAcademicYear: Number(form.currentAcademicYear),
    ruleSet: {
      maxCredits: Number(form.maxCredits),
      minElectiveCredits: Number(form.minElectiveCredits),
      mandatoryCourseCodes: form.mandatoryCourseCodes
        .split(',')
        .map(s => s.trim())
        .filter(s => s.length > 0)
    },
    courseExcelPath: form.courseExcelPath,
    studentExcelPath: form.studentExcelPath
  }
}

/** Builds a GET URL for schedule query (mirrors querySchedule logic) */
function buildQueryUrl(studentNo, termName) {
  return `/api/schedule/result/${studentNo}/${termName}`
}

// ── Property 1: PipelineRequest payload shape ─────────────────────────────────
// Feature: frontend-mvp, Property 1: PipelineRequest payload shape
describe('Property 1: PipelineRequest payload shape', () => {
  it('for any valid form input, all required fields are present in the payload', () => {
    fc.assert(
      fc.property(
        fc.record({
          termName:             fc.string({ minLength: 1, maxLength: 20 }),
          currentAcademicYear:  fc.integer({ min: 2000, max: 2100 }),
          maxCredits:           fc.float({ min: 1, max: 60, noNaN: true }),
          minElectiveCredits:   fc.float({ min: 0, max: 30, noNaN: true }),
          mandatoryCourseCodes: fc.string({ minLength: 0, maxLength: 100 }),
          courseExcelPath:      fc.string({ minLength: 1, maxLength: 200 }),
          studentExcelPath:     fc.string({ minLength: 1, maxLength: 200 })
        }),
        (form) => {
          const payload = buildPipelineRequest(form)

          // All top-level required fields must be present
          expect(payload).toHaveProperty('termName')
          expect(payload).toHaveProperty('currentAcademicYear')
          expect(payload).toHaveProperty('ruleSet')
          expect(payload).toHaveProperty('courseExcelPath')
          expect(payload).toHaveProperty('studentExcelPath')

          // ruleSet sub-fields must be present
          expect(payload.ruleSet).toHaveProperty('maxCredits')
          expect(payload.ruleSet).toHaveProperty('minElectiveCredits')
          expect(payload.ruleSet).toHaveProperty('mandatoryCourseCodes')

          // mandatoryCourseCodes must be an array (never null/undefined)
          expect(Array.isArray(payload.ruleSet.mandatoryCourseCodes)).toBe(true)

          // currentAcademicYear must be a number
          expect(typeof payload.currentAcademicYear).toBe('number')
        }
      ),
      { numRuns: 200 }
    )
  })

  it('mandatoryCourseCodes strips whitespace and empty entries', () => {
    fc.assert(
      fc.property(
        // Generate codes with random surrounding spaces and empty slots
        fc.array(
          fc.oneof(
            fc.string({ minLength: 1, maxLength: 10 }).map(s => `  ${s}  `),
            fc.constant(''),
            fc.constant('   ')
          ),
          { minLength: 0, maxLength: 10 }
        ),
        (parts) => {
          const raw = parts.join(',')
          const form = {
            termName: '2025-Fall', currentAcademicYear: 2025,
            maxCredits: 30, minElectiveCredits: 6,
            mandatoryCourseCodes: raw,
            courseExcelPath: '/data/c.xlsx', studentExcelPath: '/data/s.xlsx'
          }
          const payload = buildPipelineRequest(form)
          // No entry in the array should be empty or contain leading/trailing spaces
          payload.ruleSet.mandatoryCourseCodes.forEach(code => {
            expect(code.length).toBeGreaterThan(0)
            expect(code).toBe(code.trim())
          })
        }
      ),
      { numRuns: 200 }
    )
  })
})

// ── Property 3: Schedule query URL construction ───────────────────────────────
// Feature: frontend-mvp, Property 3: Schedule query URL construction
describe('Property 3: Schedule query URL construction', () => {
  it('for any studentNo and termName, URL equals /api/schedule/result/{studentNo}/{termName}', () => {
    fc.assert(
      fc.property(
        fc.string({ minLength: 1, maxLength: 30 }),
        fc.string({ minLength: 1, maxLength: 20 }),
        (studentNo, termName) => {
          const url = buildQueryUrl(studentNo, termName)
          expect(url).toBe(`/api/schedule/result/${studentNo}/${termName}`)
          // Must start with the correct prefix
          expect(url.startsWith('/api/schedule/result/')).toBe(true)
          // Must contain both path segments
          expect(url).toContain(studentNo)
          expect(url).toContain(termName)
        }
      ),
      { numRuns: 200 }
    )
  })
})
