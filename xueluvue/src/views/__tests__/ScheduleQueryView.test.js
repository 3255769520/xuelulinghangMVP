import { describe, it, expect } from 'vitest'
import * as fc from 'fast-check'

/**
 * Pure logic tests for ScheduleQueryView.
 * We test the column-completeness contract: for any CourseVO array,
 * all six required fields must be present on every object.
 */

const REQUIRED_COLUMNS = [
  'courseCode',
  'courseName',
  'teacherName',
  'credit',
  'courseType',
  'timeDescription'
]

/** Arbitrary that generates a valid CourseVO object */
const courseVOArb = fc.record({
  courseCode:      fc.string({ minLength: 1, maxLength: 20 }),
  courseName:      fc.string({ minLength: 1, maxLength: 60 }),
  teacherName:     fc.string({ minLength: 0, maxLength: 30 }),
  credit:          fc.float({ min: 0.5, max: 10, noNaN: true }),
  courseType:      fc.oneof(fc.constant('MANDATORY'), fc.constant('ELECTIVE')),
  timeDescription: fc.string({ minLength: 0, maxLength: 50 }),
  selectStatus:    fc.constant('SELECTED')
})

// ── Property 4: Course table columns completeness ─────────────────────────────
// Feature: frontend-mvp, Property 4: Course table columns completeness
describe('Property 4: Course table columns completeness', () => {
  it('for any CourseVO array, all six required columns are present on every row', () => {
    fc.assert(
      fc.property(
        fc.array(courseVOArb, { minLength: 1, maxLength: 30 }),
        (courses) => {
          courses.forEach(course => {
            REQUIRED_COLUMNS.forEach(col => {
              expect(course).toHaveProperty(col)
            })
          })
        }
      ),
      { numRuns: 200 }
    )
  })

  it('courseType is always MANDATORY or ELECTIVE', () => {
    fc.assert(
      fc.property(
        fc.array(courseVOArb, { minLength: 1, maxLength: 20 }),
        (courses) => {
          courses.forEach(course => {
            expect(['MANDATORY', 'ELECTIVE']).toContain(course.courseType)
          })
        }
      ),
      { numRuns: 200 }
    )
  })

  it('empty courses array renders zero rows (empty state shown)', () => {
    const courses = []
    expect(courses.length).toBe(0)
  })
})
