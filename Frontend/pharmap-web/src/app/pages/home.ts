import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-home',
  imports: [RouterLink],
  template: `
    <section class="hero">
      <h1>Trouvez et réservez vos médicaments</h1>
      <p>Déposez votre ordonnance, comparez le prix et les génériques, et vérifiez la disponibilité
        dans votre pharmacie avant de vous déplacer.</p>
      <div class="actions">
        <a class="btn" routerLink="/patient">Espace patient</a>
        <a class="btn btn-outline" routerLink="/pharmacien">Espace pharmacien</a>
      </div>
    </section>
    <section class="grid3">
      <article class="card"><h3>1. Déposer</h3><p>Le patient choisit sa pharmacie et ajoute les médicaments prescrits.</p></article>
      <article class="card"><h3>2. Valider</h3><p>Le pharmacien vérifie l'ordonnance et la valide ou la rejette avec un motif.</p></article>
      <article class="card"><h3>3. Réserver</h3><p>Les réservations utilisent l'ordonnance validée jusqu'à ce qu'elle soit entièrement utilisée.</p></article>
    </section>`,
})
export class HomePage {}
