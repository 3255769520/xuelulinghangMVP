import axios from 'axios'

/**
 * Triggers the full scheduling pipeline.
 * @param {Object} data - PipelineRequest payload
 * @returns {Promise} axios response
 */
export const runPipeline = (data) =>
  axios.post('/api/schedule/run', data)

/**
 * Queries a student's generated schedule for a given term.
 * @param {string} studentNo
 * @param {string} termName
 * @returns {Promise} axios response
 */
export const querySchedule = (studentNo, termName) =>
  axios.get(`/api/schedule/result/${studentNo}/${termName}`)
