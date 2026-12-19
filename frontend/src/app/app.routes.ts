import { Routes } from '@angular/router';
import { authGuard } from './auth/auth.guard';

export const routes: Routes = [
  { path: '', redirectTo: 'eventos', pathMatch: 'full' },
  {
    path: 'login',
    loadComponent: () => import('./auth/login.component').then((m) => m.LoginComponent),
  },
  {
    path: 'eventos',
    canActivate: [authGuard],
    loadComponent: () => import('./eventos/eventos.component').then((m) => m.EventosComponent),
  },
  { path: '**', redirectTo: 'eventos' },
];
