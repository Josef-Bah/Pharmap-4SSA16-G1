import { Routes } from '@angular/router';
import { HomePage } from './pages/home';
import { PatientPage } from './pages/patient';
import { PharmacistPage } from './pages/pharmacist';

export const routes: Routes = [
  { path: '', component: HomePage, title: 'Pharmap' },
  { path: 'patient', component: PatientPage, title: 'Pharmap · Patient' },
  { path: 'pharmacien', component: PharmacistPage, title: 'Pharmap · Pharmacien' },
  { path: '**', redirectTo: '' },
];
