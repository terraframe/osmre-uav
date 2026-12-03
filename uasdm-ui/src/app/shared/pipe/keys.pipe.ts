///
///
///

import { Pipe, PipeTransform } from '@angular/core';

@Pipe({
    name: 'keys',
    pure: false,
    standalone: true
})
export class KeysPipe implements PipeTransform {
  transform(value:any, args:string[]) : any {
    const keys = new Array<any>();
    for (const key in value) {
      keys.push({key: key, value: value[key]});
    }
    return keys;
  }
}
