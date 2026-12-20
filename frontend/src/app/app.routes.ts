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
  {
    path: 'apostas',
    canActivate: [authGuard],
    loadComponent: () => import('./apostas/apostas.component').then((m) => m.ApostasComponent),
  },
  {
    path: 'carteira',
    canActivate: [authGuard],
    loadComponent: () => import('./carteira/carteira.component').then((m) => m.CarteiraComponent),
  },
  {
    path: 'apostadores',
    canActivate: [authGuard],
    loadComponent: () => import('./apostadores/apostadores.component').then((m) => m.ApostadoresComponent),
  },
  {
    path: 'ranking',
    canActivate: [authGuard],
    loadComponent: () => import('./ranking/ranking.component').then((m) => m.RankingComponent),
  },
  { path: '**', redirectTo: 'eventos' },
];
