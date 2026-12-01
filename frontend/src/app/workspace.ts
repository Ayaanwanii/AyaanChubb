import { Component, DestroyRef, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api, Claim, Metrics, age, day, labels, marketNames, message, money, names } from './core';
@Component({ imports: [RouterLink], templateUrl: './workspace.html' })
export class Workspace {
  private api = inject(Api);
  private destroy = inject(DestroyRef);
  staff = this.api.user()?.role === 'STAFF';
  rows = signal<Claim[]>([]);
  totals = signal<Metrics | null>(null);
  loading = signal(true);
  error = signal('');
  filter = signal('Open');
  names = names;
  labels = labels;
  marketNames = marketNames;
  day = day;
  age = age;
  money = money;
  private active = false;
  constructor() {
    void this.load();
    if (this.staff) {
      const id = setInterval(() => void this.load(), 10000);
      this.destroy.onDestroy(() => clearInterval(id));
    }
  }
  async load() {
    if (this.active) return;
    this.active = true;
    try {
      const [rows, m] = await Promise.all([
        this.api.get<Claim[]>(this.staff ? '/staff/claims' : '/claims/mine'),
        this.staff ? this.api.get<Metrics>('/staff/dashboard') : null,
      ]);
      this.rows.set(rows);
      this.totals.set(m);
      this.error.set('');
    } catch (e) {
      this.error.set(message(e));
    } finally {
      this.active = false;
      this.loading.set(false);
    }
  }
  shown() {
    return this.rows().filter(
      (c) =>
        !this.staff ||
        this.filter() === 'All' ||
        (this.filter() === 'Mine'
          ? c.assignee === this.api.user()?.name && !this.closed(c)
          : !this.closed(c)),
    );
  }
  closed(c: Claim) {
    return c.status === 'SETTLED' || c.status === 'REJECTED';
  }
  time(v: string) {
    return new Date(v).toLocaleTimeString([], {
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
    });
  }
}
