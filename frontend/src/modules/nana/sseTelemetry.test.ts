import { describe, expect, it, vi } from 'vitest'
import {
  createBrowserSseTelemetry,
  SseTelemetry,
} from './sseTelemetry'

function clock(...values: number[]): () => number {
  const remaining = [...values]
  return () => {
    const value = remaining.shift()
    if (value === undefined) {
      throw new Error('test clock exhausted')
    }
    return value
  }
}

describe('SseTelemetry', () => {
  it('records receive/render timing, counts and terminal drain', () => {
    const sink = vi.fn()
    const telemetry = new SseTelemetry(
      sink,
      clock(100, 110, 125, 140, 170, 185, 190),
    )

    telemetry.received('status', 1, 0)
    telemetry.received('content', 2, 4)
    telemetry.rendered('content', 2)
    telemetry.received('done', 3, 0)
    telemetry.rendered('content', 2)
    telemetry.renderComplete()

    expect(telemetry.snapshot()).toEqual(
      expect.objectContaining({
        supported: true,
        receivedEvents: 3,
        receivedCharacters: 4,
        renderedCharacters: 4,
        outOfOrderEvents: 0,
        eventsAfterDone: 0,
        firstEventMs: 10,
        firstContentMs: 25,
        firstRenderedMs: 40,
        doneReceivedMs: 70,
        renderCompleteMs: 90,
        terminalDrainMs: 20,
      }),
    )
    expect(sink).toHaveBeenCalledOnce()
    expect(JSON.stringify(sink.mock.calls)).not.toContain('content')
  })

  it('detects sequence regressions and events after done', () => {
    const telemetry = new SseTelemetry(
      vi.fn(),
      clock(0, 1, 2, 3, 4),
    )

    telemetry.received('status', 2, 0)
    telemetry.received('status', 1, 0)
    telemetry.received('done', 3, 0)
    telemetry.received('content', 4, 3)

    expect(telemetry.snapshot()).toEqual(
      expect.objectContaining({
        outOfOrderEvents: 1,
        eventsAfterDone: 1,
      }),
    )
  })

  it('is a no-op without an explicit benchmark sink', () => {
    const telemetry = new SseTelemetry(undefined, () => 123)

    telemetry.received('content', 1, 100)
    telemetry.rendered('content', 100)
    telemetry.renderComplete()

    expect(telemetry.snapshot()).toEqual({
      supported: false,
      reason: 'benchmark sink not configured',
    })
    expect(JSON.stringify(telemetry)).not.toContain('100')
  })

  it('uses only an explicitly injected browser benchmark sink', () => {
    const sink = vi.fn()
    window.__CAREERCOMPANION_NANA_BENCHMARK_SINK__ = sink

    const telemetry = createBrowserSseTelemetry(() => 10)
    telemetry.received('done', 1, 0)
    telemetry.renderComplete()

    expect(sink).toHaveBeenCalledOnce()
    delete window.__CAREERCOMPANION_NANA_BENCHMARK_SINK__
    expect(createBrowserSseTelemetry(() => 10).snapshot()).toEqual({
      supported: false,
      reason: 'benchmark sink not configured',
    })
  })

  it('enables browser-only result summaries with an explicit URL flag', () => {
    window.history.replaceState({}, '', '/?nanaBenchmark=1')
    const telemetry = createBrowserSseTelemetry(clock(0, 10, 20))

    expect(document.documentElement.dataset.nanaBenchmark).toBe('active')
    telemetry.received('done', 1, 0)
    telemetry.renderComplete()

    expect(window.__CAREERCOMPANION_NANA_BENCHMARK_RESULTS__).toEqual([
      expect.objectContaining({
        supported: true,
        receivedEvents: 1,
        doneReceivedMs: 10,
        renderCompleteMs: 20,
      }),
    ])
    expect(
      JSON.parse(
        document.documentElement.dataset.nanaBenchmarkResult || '{}',
      ),
    ).toEqual(
      expect.objectContaining({
        supported: true,
        receivedEvents: 1,
      }),
    )
    delete window.__CAREERCOMPANION_NANA_BENCHMARK_RESULTS__
    delete document.documentElement.dataset.nanaBenchmark
    delete document.documentElement.dataset.nanaBenchmarkResult
    window.history.replaceState({}, '', '/')
  })
})
