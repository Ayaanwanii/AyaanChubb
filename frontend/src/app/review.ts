import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { Api, ApiError, Detail, day, labels, marketNames, message, money, names } from './core';

@Component({ imports: [FormsModule, RouterLink], templateUrl: './review.html' })
export class Review {
  private api = inject(Api);
  private id = inject(ActivatedRoute).snapshot.paramMap.get('id')!;
  user = this.api.user()!;
  staff = this.user.role === 'STAFF';
  d = signal<Detail | null>(null);
  busy = signal(false);
  error = signal('');
  loading = signal(true);
  reserve: number | null = null;
  settlement: number | null = null;
  reason = '';
  question = '';
  reply = '';
  outcome = 'SETTLED';
  names = names;
  labels = labels;
  markets = marketNames;
  money = money;
  day = day;
  constructor() {
    void this.refresh();
  }
  async refresh() {
    this.loading.set(true);
    try {
      this.apply(await this.api.get<Detail>('/claims/' + this.id));
      this.error.set('');
    } catch (e) {
      this.error.set(message(e));
    } finally {
      this.loading.set(false);
    }
  }
  private apply(value: Detail) {
    this.d.set(value);
    this.reserve = value.reserve;
  }
  async act(action: 'pickup' | 'assessment' | 'questions' | 'reply' | 'decision') {
    const d = this.d();
    if (!d || this.busy() || this.loading()) return;
    this.busy.set(true);
    this.error.set('');
    const body: Record<string, unknown> = { version: d.claim.version };
    let path = '/staff/claims/' + this.id + '/' + action;
    if (action === 'assessment') body['reserve'] = this.reserve;
    if (action === 'questions') body['text'] = this.question;
    if (action === 'reply') {
      body['text'] = this.reply;
      path = '/claims/' + this.id + '/questions/' + d.questionId + '/reply';
    }
    if (action === 'decision') {
      body['outcome'] = this.outcome;
      body['reason'] = this.reason;
      if (this.outcome === 'SETTLED') body['settlement'] = this.settlement;
    }
    try {
      this.apply(
        await this.api.write<Detail>(action === 'assessment' ? 'PUT' : 'POST', path, body),
      );
      if (action === 'reply') this.reply = '';
      if (action === 'questions') this.question = '';
    } catch (e) {
      if (e instanceof ApiError && e.status === 409) await this.refresh();
      this.error.set(message(e));
    } finally {
      this.busy.set(false);
    }
  }
}
