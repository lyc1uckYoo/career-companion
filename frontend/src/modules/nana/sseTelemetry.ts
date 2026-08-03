export interface SseTelemetrySnapshot {
  supported: true
  receivedEvents: number
  receivedCharacters: number
  renderedCharacters: number
  outOfOrderEvents: number
  eventsAfterDone: number
  firstEventMs: number | null
  firstContentMs: number | null
  firstRenderedMs: number | null
  doneReceivedMs: number | null
  renderCompleteMs: number | null
  terminalDrainMs: number | null
}

export type DisabledSseTelemetrySnapshot = {
  supported: false
  reason: 'benchmark sink not configured'
}

export type SseTelemetryResult =
  | SseTelemetrySnapshot
  | DisabledSseTelemetrySnapshot

export type SseTelemetrySink = (snapshot: SseTelemetrySnapshot) => void

declare global {
  interface Window {
    __CAREERCOMPANION_NANA_BENCHMARK_SINK__?: SseTelemetrySink
    __CAREERCOMPANION_NANA_BENCHMARK_RESULTS__?: SseTelemetrySnapshot[]
  }
}

export function createBrowserSseTelemetry(
  now?: () => number,
): SseTelemetry {
  const sink = resolveBrowserBenchmarkSink()
  return new SseTelemetry(sink, now)
}

function resolveBrowserBenchmarkSink(): SseTelemetrySink | undefined {
  if (typeof window === 'undefined') return undefined
  if (window.__CAREERCOMPANION_NANA_BENCHMARK_SINK__) {
    return window.__CAREERCOMPANION_NANA_BENCHMARK_SINK__
  }
  if (
    new URLSearchParams(window.location.search).get('nanaBenchmark') !== '1'
  ) {
    return undefined
  }
  window.__CAREERCOMPANION_NANA_BENCHMARK_RESULTS__ ??= []
  document.documentElement.dataset.nanaBenchmark = 'active'
  return (snapshot) => {
    window.__CAREERCOMPANION_NANA_BENCHMARK_RESULTS__?.push(snapshot)
    document.documentElement.dataset.nanaBenchmarkResult =
      JSON.stringify(snapshot)
  }
}

export class SseTelemetry {
  private readonly enabled: boolean
  private readonly startedAt: number
  private receivedEvents = 0
  private receivedCharacters = 0
  private renderedCharacters = 0
  private outOfOrderEvents = 0
  private eventsAfterDone = 0
  private lastSequence = 0
  private firstEventAt: number | null = null
  private firstContentAt: number | null = null
  private firstRenderedAt: number | null = null
  private doneReceivedAt: number | null = null
  private renderCompleteAt: number | null = null

  constructor(
    private readonly sink?: SseTelemetrySink,
    private readonly now: () => number = () => performance.now(),
  ) {
    this.enabled = typeof sink === 'function'
    this.startedAt = this.enabled ? this.now() : 0
  }

  received(eventType: string, sequence: number, characters: number): void {
    if (!this.enabled) return
    const timestamp = this.now()
    if (this.doneReceivedAt !== null) {
      this.eventsAfterDone += 1
    }
    if (sequence <= this.lastSequence) {
      this.outOfOrderEvents += 1
    }
    this.lastSequence = Math.max(this.lastSequence, sequence)
    this.receivedEvents += 1
    this.receivedCharacters += Math.max(0, characters)
    this.firstEventAt ??= timestamp
    if (
      eventType === 'content'
      && characters > 0
      && this.firstContentAt === null
    ) {
      this.firstContentAt = timestamp
    }
    if (eventType === 'done' || eventType === 'error') {
      this.doneReceivedAt ??= timestamp
    }
  }

  rendered(eventType: string, characters: number): void {
    if (!this.enabled || characters <= 0) return
    const timestamp = this.now()
    if (
      (eventType === 'content' || eventType === 'reasoning')
      && this.firstRenderedAt === null
    ) {
      this.firstRenderedAt = timestamp
    }
    this.renderedCharacters += characters
  }

  renderComplete(): void {
    if (!this.enabled) return
    this.renderCompleteAt = this.now()
    this.sink?.(this.snapshot() as SseTelemetrySnapshot)
  }

  snapshot(): SseTelemetryResult {
    if (!this.enabled) {
      return {
        supported: false,
        reason: 'benchmark sink not configured',
      }
    }
    return {
      supported: true,
      receivedEvents: this.receivedEvents,
      receivedCharacters: this.receivedCharacters,
      renderedCharacters: this.renderedCharacters,
      outOfOrderEvents: this.outOfOrderEvents,
      eventsAfterDone: this.eventsAfterDone,
      firstEventMs: this.elapsed(this.firstEventAt),
      firstContentMs: this.elapsed(this.firstContentAt),
      firstRenderedMs: this.elapsed(this.firstRenderedAt),
      doneReceivedMs: this.elapsed(this.doneReceivedAt),
      renderCompleteMs: this.elapsed(this.renderCompleteAt),
      terminalDrainMs:
        this.doneReceivedAt !== null && this.renderCompleteAt !== null
          ? Math.max(0, this.renderCompleteAt - this.doneReceivedAt)
          : null,
    }
  }

  private elapsed(timestamp: number | null): number | null {
    return timestamp === null
      ? null
      : Math.max(0, timestamp - this.startedAt)
  }
}
