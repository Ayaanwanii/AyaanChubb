import { Component, inject } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { Api, names } from './core';
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink],
  template: ` <header class="top">
      <div class="top-inner">
        <a class="brand" [routerLink]="api.user() ? '/desk' : '/'"
          ><span class="monogram" aria-hidden="true">C</span> Claims Desk</a
        >
        @if (api.user(); as user) {
          <div class="account">
            <span
              >{{ names[user.name] }}
              <small>{{ user.role === 'STAFF' ? 'Claims officer' : 'Claimant' }}</small></span
            ><button class="quiet" (click)="leave()">Sign out</button>
          </div>
        }
      </div>
    </header>
    <main><router-outlet /></main>`,
})
export class App {
  api = inject(Api);
  router = inject(Router);
  names = names;
  leave() {
    this.api.signOut();
    void this.router.navigateByUrl('/');
  }
}
