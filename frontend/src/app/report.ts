import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Api, Detail, marketNames, message } from './core';
@Component({
  imports: [FormsModule, RouterLink],
  template: ` <a class="back" routerLink="/desk">← My claims</a>
    <div class="pagehead"><h1>Report an incident</h1></div>
    <form class="panel formbox" (ngSubmit)="submit()">
      <h2>Incident details</h2>
      <div class="fields">
        <label
          >Claim type<select name="kind" [(ngModel)]="kind">
            <option value="PROPERTY">Property</option>
            <option value="MOTOR">Motor</option>
          </select></label
        >
        <label
          >Market<select required name="market" [(ngModel)]="market">
            @for (code of codes(); track code) {
              <option [value]="code">{{ names[code] }}</option>
            }
          </select></label
        >
        <label
          >Incident date<input type="date" name="date" required [max]="today" [(ngModel)]="date"
        /></label>
        <label
          >Claimed amount ({{ markets()[market] || '…' }})<input
            type="number"
            name="amount"
            min="0.01"
            step="0.01"
            required
            [(ngModel)]="amount"
        /></label>
      </div>
      <label
        >What happened?<textarea
          required
          maxlength="1500"
          rows="4"
          name="description"
          [(ngModel)]="description"
        ></textarea>
      </label>
      @if (error()) {
        <p class="error" role="alert">{{ error() }}</p>
      }
      <div class="actions">
        <a class="quiet" routerLink="/desk">Cancel</a
        ><button class="primary" [disabled]="busy() || !codes().length">
          {{ busy() ? 'Submitting…' : 'Submit claim' }}
        </button>
      </div>
    </form>`,
})
export class Report {
  private api = inject(Api);
  private router = inject(Router);
  kind = 'PROPERTY';
  market = 'MY';
  description = '';
  date = '';
  amount: number | null = null;
  today = new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);
  names = marketNames;
  markets = signal<Record<string, string>>({});
  busy = signal(false);
  error = signal('');
  constructor() {
    this.api
      .get<Record<string, string>>('/markets')
      .then((v) => this.markets.set(v))
      .catch((e) => this.error.set(message(e)));
  }
  codes() {
    return Object.keys(this.markets());
  }
  async submit() {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    try {
      const result = await this.api.write<Detail>('POST', '/claims', {
        kind: this.kind,
        market: this.market,
        description: this.description,
        incidentDate: this.date,
        amount: this.amount,
      });
      await this.router.navigate(['/claims', result.claim.id]);
    } catch (e) {
      this.error.set(message(e));
    } finally {
      this.busy.set(false);
    }
  }
}
