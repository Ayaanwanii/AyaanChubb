import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { Api } from './core';
import { Login } from './login';
import { Workspace } from './workspace';
import { Report } from './report';
import { Review } from './review';

const signedIn: CanActivateFn = () =>
  inject(Api).user() !== null || inject(Router).createUrlTree(['/']);
const claimant: CanActivateFn = () =>
  inject(Api).user()?.role === 'CLAIMANT' || inject(Router).createUrlTree(['/desk']);
export const routes: Routes = [
  { path: '', component: Login },
  { path: 'desk', component: Workspace, canActivate: [signedIn] },
  { path: 'report', component: Report, canActivate: [signedIn, claimant] },
  { path: 'claims/:id', component: Review, canActivate: [signedIn] },
  { path: '**', redirectTo: '' },
];
