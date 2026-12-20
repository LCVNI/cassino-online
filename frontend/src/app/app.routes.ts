import { ActivatedRouteSnapshot, Routes } from '@angular/router';
import { inject } from '@angular/core';
import { of } from 'rxjs';
import { CassinoService } from './cassino.service';
import { authGuard } from './auth/auth.guard';

export const routes: Routes = [
  { path: '', redirectTo: 'eventos', pathMatch: 'full' },
  {
    path: 'login',
    loadComponent: () => import('./auth/login.component').then((m) => m.LoginComponent),
  },
  {
    path: 'eventos',
    pathMatch: 'full',
    canActivate: [authGuard],
    loadComponent: () => import('./eventos/eventos.component').then((m) => m.EventosComponent),
    resolve: {
      evento: () => of(null),
    },
  },
  {
    path: 'eventos/new',
    canActivate: [authGuard],
    loadComponent: () => import('./eventos/eventos.component').then((m) => m.EventosComponent),
    resolve: {
      evento: () => of(null),
    },
  },
  {
    path: 'eventos/edit/:id',
    canActivate: [authGuard],
    loadComponent: () => import('./eventos/eventos.component').then((m) => m.EventosComponent),
    resolve: {
      evento: (route: ActivatedRouteSnapshot) => {
        const id = Number(route.paramMap.get('id'));
        return id > 0 ? inject(CassinoService).buscarEvento(id) : of(null);
      },
    },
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
