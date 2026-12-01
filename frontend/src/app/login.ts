import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Api, message } from './core';
@Component({
  imports: [FormsModule],
  template: ` <section class="welcome">
    <div class="intro">
      <div class="rule"></div>
      <h1>Claims<br />workspace<span>.</span></h1>
      <p>Report an incident, follow a claim or review your team’s open cases.</p>
    </div>
    <form class="login panel" (ngSubmit)="enter()">
      <h2>Open your workspace</h2>
      <label
        >Demo account<select name="account" [(ngModel)]="name">
          <optgroup label="Claimants">
            <option value="alex">Alex Tan · Claimant</option>
            <option value="sam">Sam Lim · Claimant</option>
          </optgroup>
          <optgroup label="Claims officers">
            <option value="mira">Mira Chen · Officer</option>
            <option value="lee">Lee Wong · Officer</option>
          </optgroup>
        </select></label
      >
      <p class="muted">These accounts use fictional claim records.</p>
      @if (error()) {
        <p class="error" role="alert">{{ error() }}</p>
      }
      <button class="primary" [disabled]="busy()">
        {{ busy() ? 'Opening…' : 'Open workspace' }} <span aria-hidden="true">→</span>
      </button>
    </form>
  </section>`,
})
export class Login {
  api = inject(Api);
  router = inject(Router);
  name = 'alex';
  busy = signal(false);
  error = signal('');
  async enter() {
    this.busy.set(true);
    this.error.set('');
    try {
      await this.api.signIn(this.name, 'demo-' + this.name);
      await this.router.navigateByUrl('/desk');
    } catch (e) {
      this.error.set(message(e));
    } finally {
      this.busy.set(false);
    }
  }
}
