import { Injectable, signal } from '@angular/core';

export type Role = 'STAFF' | 'CLAIMANT';
export interface User {
  name: string;
  role: Role;
}
export type Status = 'SUBMITTED' | 'IN_REVIEW' | 'AWAITING_INFORMATION' | 'SETTLED' | 'REJECTED';
export interface Claim {
  id: string;
  reference: string;
  kind: string;
  market: string;
  currency: string;
  status: Status;
  claimant: string;
  assignee: string | null;
  createdAt: string;
  amount: number;
  version: number;
}
export interface Detail {
  claim: Claim;
  description: string;
  incidentDate: string;
  reserve: number | null;
  questionId: string | null;
  reason: string | null;
  settlement: number | null;
  notified: boolean;
  timeline: {
    action: string;
    actor: string;
    detail: string;
    occurredAt: string;
    questionId: string | null;
  }[];
}
export interface Metrics {
  asOf: string;
  open: number;
  unassigned: number;
  byOfficer: Record<string, number>;
  byStatus: Record<string, number>;
  settled: number;
  rejected: number;
  exposure: { market: string; currency: string; reserve: number; unestimated: number }[];
}
export const names: Record<string, string> = {
  alex: 'Alex Tan',
  sam: 'Sam Lim',
  mira: 'Mira Chen',
  lee: 'Lee Wong',
};
export const labels: Record<Status, string> = {
  SUBMITTED: 'Submitted',
  IN_REVIEW: 'In review',
  AWAITING_INFORMATION: 'Awaiting information',
  SETTLED: 'Settled',
  REJECTED: 'Rejected',
};
export const marketNames: Record<string, string> = {
  AU: 'Australia',
  HK: 'Hong Kong',
  MY: 'Malaysia',
  NZ: 'New Zealand',
  SG: 'Singapore',
  TH: 'Thailand',
};
export const money = (value: number, currency: string) =>
  new Intl.NumberFormat('en', { style: 'currency', currency, currencyDisplay: 'code' }).format(
    value,
  );
export const day = (value: string) =>
  new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }).format(
    new Date(value.length === 10 ? value + 'T12:00:00' : value),
  );
export const age = (value: string) =>
  Math.max(0, Math.floor((Date.now() - Date.parse(value)) / 86400000));
export const message = (error: unknown) =>
  error instanceof Error ? error.message : 'Request failed. Please try again.';
export class ApiError extends Error {
  constructor(
    public status: number,
    text: string,
  ) {
    super(text);
  }
}

@Injectable({ providedIn: 'root' })
export class Api {
  readonly user = signal<User | null>(null);
  private auth = '';

  async signIn(name: string, password: string) {
    this.auth = 'Basic ' + btoa(name + ':' + password);
    try {
      this.user.set(await this.get<User>('/me'));
    } catch (error) {
      this.signOut();
      throw error;
    }
  }
  signOut() {
    this.user.set(null);
    this.auth = '';
  }
  get<T>(path: string) {
    return this.request<T>('GET', path);
  }
  async write<T>(method: string, path: string, body: object) {
    const csrf = await this.get<{ token: string }>('/csrf');
    return this.request<T>(method, path, body, csrf.token);
  }
  private async request<T>(
    method: string,
    path: string,
    body?: object,
    token?: string,
  ): Promise<T> {
    const headers: Record<string, string> = { Authorization: this.auth };
    if (token) headers['X-XSRF-TOKEN'] = token;
    if (body) headers['Content-Type'] = 'application/json';
    const res = await fetch('/api' + path, {
      method,
      headers,
      body: body ? JSON.stringify(body) : undefined,
      credentials: 'same-origin',
    });
    if (!res.ok) {
      const problem = await res.json().catch(() => ({}));
      const fields = Object.entries(problem.fields ?? {})
        .map(([k, v]) => k + ' ' + v)
        .join(', ');
      throw new ApiError(
        res.status,
        fields ||
          problem.message ||
          (res.status === 401
            ? 'Sign-in failed. Check your account details.'
            : 'This action is unavailable.'),
      );
    }
    return res.json() as Promise<T>;
  }
}
