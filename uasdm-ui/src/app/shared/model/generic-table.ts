///
///
///

import { PageResult } from "./page";

export interface GenericTableService {
    page(criteria: object, baseUrl?: string): Promise<PageResult<object>>;
}

export class GenericTableConfig {
    service: GenericTableService;
    remove: boolean;
    view?: boolean;
    edit?: boolean;
    create?: boolean;
    label: string;
    sort?: {field: string, order: number};
}

export class GenericTableColumn {
    header: string;
    type: string;
    sortable: boolean;
    field?: string;
    baseUrl?: string;
    urlField?: string;
    text?: string
    filter?: boolean;
    columnType?: Function;
}

export class TableEvent {
    type: string;
    row?: object;
    col?: GenericTableColumn;
}